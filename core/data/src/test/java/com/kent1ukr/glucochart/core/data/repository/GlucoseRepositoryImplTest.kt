package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.AuthTicket
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.GlucoseMeasurementDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphDataDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.LogbookResponse
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.testing.FakeAlertSink
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class GlucoseRepositoryImplTest {

    private class FakeApi(
        var graphResult: (patientId: String) -> GraphResponse = { error("graph not expected") },
        var result: () -> ConnectionsResponse,
    ) : ConnectionsApi {
        var calls = 0
        val graphRequests = mutableListOf<String>()
        override suspend fun connections(): ConnectionsResponse { calls++; return result() }
        override suspend fun graph(patientId: String): GraphResponse { graphRequests += patientId; return graphResult(patientId) }
        override suspend fun logbook(patientId: String): LogbookResponse = error("logbook not expected")
    }

    private class InMemoryDao : GlucoseDao {
        val rows = MutableStateFlow<List<GlucoseReadingEntity>>(emptyList())
        override suspend fun upsertAll(readings: List<GlucoseReadingEntity>) = readings.forEach { reading ->
            rows.value = rows.value.filterNot {
                it.patientId == reading.patientId && it.timestampMillis == reading.timestampMillis
            } + reading
        }
        override suspend fun readingsSince(patientId: String, sinceMillis: Long) =
            rows.value.filter { it.patientId == patientId && it.timestampMillis >= sinceMillis }.sortedBy { it.timestampMillis }
        override suspend fun latest() = rows.value.maxByOrNull { it.timestampMillis }
        override fun observeLatest(): Flow<GlucoseReadingEntity?> = rows.map { list -> list.maxByOrNull { it.timestampMillis } }
        override suspend fun deleteOlderThan(cutoffMillis: Long) {
            rows.value = rows.value.filter { it.timestampMillis >= cutoffMillis }
        }
    }

    private val now = Instant.now()
    private fun apiTime(instant: Instant) =
        DateTimeFormatter.ofPattern("M/d/yyyy h:mm:ss a", Locale.US).withZone(ZoneOffset.UTC).format(instant)

    private fun response(
        measurementAt: Instant? = now.minusSeconds(60),
        status: Int = 0,
        ticket: AuthTicket? = AuthTicket(token = "refreshed", expires = 1),
        isHigh: Boolean = false,
        isLow: Boolean = false,
    ) = ConnectionsResponse(
        status = status,
        data = listOf(
            ConnectionDto(
                patientId = "p1",
                glucoseMeasurement = measurementAt?.let {
                    GlucoseMeasurementDto(factoryTimestamp = apiTime(it), valueInMgPerDl = 120.0, glucoseUnits = 1, value = 120.0, trendArrow = 3, isHigh = isHigh, isLow = isLow)
                },
            )
        ),
        ticket = ticket,
    )

    private val signedIn = FakeSessionRepository(SessionState.SignedIn(testUser()))
    private val dao = InMemoryDao()
    private val sink = FakeAlertSink()
    private val patientDao = FakePatientDao()
    private val selection = PatientSelection(patientDao, sink)

    @Test
    fun `stores the latest reading and the refreshed token`() = runTest {
        val repo = GlucoseRepositoryImpl(FakeApi { response() }, dao, signedIn, selection)

        val result = repo.refresh()

        assertTrue(result is RefreshResult.Updated)
        assertEquals(120.0, repo.latestOnce()!!.valueMgDl, 0.0)
        assertEquals("refreshed", signedIn.updatedToken)
    }

    @Test
    fun `does not call the API when signed out`() = runTest {
        val api = FakeApi { response() }
        val result = GlucoseRepositoryImpl(api, dao, FakeSessionRepository(SessionState.SignedOut), selection).refresh()
        assertEquals(RefreshResult.NotSignedIn, result)
        assertEquals(0, api.calls)
    }

    @Test
    fun `no measurement means NoData`() = runTest {
        val result = GlucoseRepositoryImpl(FakeApi { response(measurementAt = null) }, dao, signedIn, selection).refresh()
        assertEquals(RefreshResult.NoData, result)
        assertNull(dao.latest())
    }

    @Test
    fun `errors are reported, not thrown`() = runTest {
        fun http(code: Int): ConnectionsResponse =
            throw HttpException(Response.error<Any>(code, "".toResponseBody()))

        assertEquals(RefreshResult.Unauthorized, GlucoseRepositoryImpl(FakeApi { http(401) }, dao, signedIn, selection).refresh())
        assertEquals(RefreshResult.Failed(500), GlucoseRepositoryImpl(FakeApi { http(500) }, dao, signedIn, selection).refresh())
        assertEquals(RefreshResult.NetworkError, GlucoseRepositoryImpl(FakeApi { throw IOException() }, dao, signedIn, selection).refresh())
        assertEquals(RefreshResult.Failed(4), GlucoseRepositoryImpl(FakeApi { response(status = 4) }, dao, signedIn, selection).refresh())
    }

    @Test
    fun `Retry-After in seconds is passed on, other forms are ignored`() = runTest {
        fun tooMany(retryAfter: String): ConnectionsResponse = throw HttpException(
            Response.error<Any>(
                "".toResponseBody(),
                okhttp3.Response.Builder()
                    .request(okhttp3.Request.Builder().url("https://example.com/").build())
                    .protocol(okhttp3.Protocol.HTTP_1_1)
                    .code(429).message("Too Many Requests")
                    .header("Retry-After", retryAfter)
                    .build(),
            )
        )
        suspend fun refresh(retryAfter: String) =
            GlucoseRepositoryImpl(FakeApi { tooMany(retryAfter) }, dao, signedIn, selection).refresh()

        assertEquals(RefreshResult.Failed(429, 120_000), refresh("120"))
        assertEquals(RefreshResult.Failed(429, null), refresh("Wed, 21 Oct 2026 07:28:00 GMT"))
        assertEquals(RefreshResult.Failed(429, null), refresh("-5"))
    }

    @Test
    fun `history older than 24 hours is pruned`() = runTest {
        val api = FakeApi { response(measurementAt = now.minusSeconds(25 * 3600)) }
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, selection)
        repo.refresh()
        api.result = { response(measurementAt = now.minusSeconds(60)) }
        repo.refresh()
        assertEquals(1, dao.rows.value.size)
    }

    private fun measurement(at: Instant, mgDl: Double) =
        GlucoseMeasurementDto(factoryTimestamp = apiTime(at), valueInMgPerDl = mgDl, glucoseUnits = 1, value = mgDl, trendArrow = 3)

    private fun graph(latestAt: Instant?, vararg history: Pair<Instant, Double>) = GraphResponse(
        status = 0,
        data = GraphDataDto(
            connection = ConnectionDto(
                patientId = "p1", targetLow = 70.0, targetHigh = 180.0,
                glucoseMeasurement = latestAt?.let { measurement(it, 140.0) },
            ),
            // Like real responses: graphData points carry no trend arrow.
            graphData = history.map { (at, v) -> measurement(at, v).copy(trendArrow = null) },
        ),
        ticket = AuthTicket(token = "graph-token", expires = 1),
    )

    @Test
    fun `graph ends with the latest measurement when it is newer than graphData`() = runTest {
        val api = FakeApi(
            result = { response() },
            graphResult = { graph(now.minusSeconds(60), now.minusSeconds(1800) to 100.0, now.minusSeconds(900) to 120.0) },
        )
        val result = GlucoseRepositoryImpl(api, dao, signedIn, selection).loadGraph() as GraphResult.Loaded

        assertEquals(listOf(100.0, 120.0, 140.0), result.graph.points.map { it.valueMgDl })
        assertEquals(140.0, result.graph.latest.valueMgDl, 0.0)
        assertEquals(70.0, result.graph.targetLowMgDl!!, 0.0)
        assertEquals(180.0, result.graph.targetHighMgDl!!, 0.0)
        assertEquals(140.0, dao.latest()!!.valueMgDl, 0.0) // stored like any other fetch
        assertEquals("graph-token", signedIn.updatedToken)
    }

    @Test
    fun `graph history is stored and read back with the patient's targets`() = runTest {
        val api = FakeApi(
            result = { response().copy(data = listOf(ConnectionDto(patientId = "p1", targetLow = 72.0, targetHigh = 162.0))) },
            graphResult = { graph(now.minusSeconds(60), now.minusSeconds(1800) to 100.0, now.minusSeconds(900) to 120.0) },
        )
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, selection)
        repo.loadGraph()

        val stored = repo.storedGraph(sinceMillis = now.minusSeconds(3600).toEpochMilli())!!
        assertEquals(listOf(100.0, 120.0, 140.0), stored.points.map { it.valueMgDl })
        // Targets come from the cached connections list, refreshed every minute.
        assertEquals(72.0, stored.targetLowMgDl!!, 0.0)
        assertEquals(162.0, stored.targetHighMgDl!!, 0.0)
    }

    @Test
    fun `stored graph starts at the requested time and is empty without a patient`() = runTest {
        val api = FakeApi(
            result = { response() },
            graphResult = { graph(now.minusSeconds(60), now.minusSeconds(1800) to 100.0, now.minusSeconds(900) to 120.0) },
        )
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, selection)
        assertNull(repo.storedGraph(0))

        repo.loadGraph()
        val stored = repo.storedGraph(sinceMillis = now.minusSeconds(1000).toEpochMilli())!!
        assertEquals(listOf(120.0, 140.0), stored.points.map { it.valueMgDl })
    }

    @Test
    fun `stored graph skips the per-minute readings between history points`() = runTest {
        val api = FakeApi(
            result = { response() },
            graphResult = { graph(now.minusSeconds(60), now.minusSeconds(1800) to 100.0, now.minusSeconds(900) to 120.0) },
        )
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, selection)
        repo.loadGraph()
        // Readings the refresh loop stores every minute, between and after the history points.
        for (secondsAgo in listOf(1740L, 1500L, 1200L, 960L, 840L, 600L)) {
            api.result = { response(measurementAt = now.minusSeconds(secondsAgo)) }
            repo.refresh()
        }
        assertEquals(9, dao.rows.value.size)

        val stored = repo.storedGraph(sinceMillis = now.minusSeconds(3600).toEpochMilli())!!
        assertEquals(listOf(1800L, 900L, 60L), stored.points.map { (now.toEpochMilli() - it.timestampMillis) / 1000 })
        assertEquals(listOf(100.0, 120.0, 140.0), stored.points.map { it.valueMgDl })
    }

    @Test
    fun `latest equal to the last graph point is not duplicated`() = runTest {
        val last = now.minusSeconds(900)
        val api = FakeApi(result = { response() }, graphResult = { graph(last, now.minusSeconds(1800) to 100.0, last to 140.0) })
        val result = GlucoseRepositoryImpl(api, dao, signedIn, selection).loadGraph() as GraphResult.Loaded
        assertEquals(2, result.graph.points.size)
    }

    @Test
    fun `graph is for the selected patient, chosen from connections the first time`() = runTest {
        val api = FakeApi(result = { response() }, graphResult = { graph(now.minusSeconds(60)) })
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, selection)

        repo.loadGraph() // nothing selected yet
        assertEquals(1, api.calls)
        assertEquals("p1", patientDao.selected.value)
        repo.loadGraph() // the selection is stored
        assertEquals(1, api.calls)
        assertEquals(listOf("p1", "p1"), api.graphRequests)
    }

    // --- several patients ---

    private fun twoPatients() = ConnectionsResponse(
        status = 0,
        data = listOf("p1" to 100.0, "p2" to 200.0).map { (id, mgDl) ->
            ConnectionDto(patientId = id, firstName = id.uppercase(), glucoseMeasurement = measurement(now.minusSeconds(60), mgDl))
        },
    )

    @Test
    fun `the first patient is selected by default and the list is cached`() = runTest {
        val result = GlucoseRepositoryImpl(FakeApi { twoPatients() }, dao, signedIn, selection).refresh()

        assertEquals(100.0, (result as RefreshResult.Updated).reading.valueMgDl, 0.0)
        assertEquals("p1", patientDao.selected.value)
        assertEquals(listOf("p1", "p2"), patientDao.rows.value.map { it.id })
    }

    @Test
    fun `the selected patient's reading is stored`() = runTest {
        patientDao.selected.value = "p2"
        val result = GlucoseRepositoryImpl(FakeApi { twoPatients() }, dao, signedIn, selection).refresh()

        assertEquals("p2", (result as RefreshResult.Updated).reading.patientId)
        assertEquals(200.0, dao.latest()!!.valueMgDl, 0.0)
    }

    @Test
    fun `a patient who stopped sharing falls back to the first one`() = runTest {
        patientDao.selected.value = "gone"
        var readingsDeleted = false
        patientDao.onDeleteReadings = { readingsDeleted = true }

        GlucoseRepositoryImpl(FakeApi { twoPatients() }, dao, signedIn, selection).refresh()

        assertEquals("p1", patientDao.selected.value)
        assertTrue(readingsDeleted)
        assertEquals(1, sink.clears)
    }

    @Test
    fun `a graph that arrives after a switch to another patient is not stored`() = runTest {
        patientDao.selected.value = "p1"
        val api = FakeApi(result = { response() }, graphResult = {
            patientDao.selected.value = "p2" // the user switches while the request runs
            graph(now.minusSeconds(60))
        })

        val result = GlucoseRepositoryImpl(api, dao, signedIn, selection).loadGraph()

        assertEquals(GraphResult.NoData, result)
        assertNull(dao.latest())
        assertTrue(dao.rows.value.isEmpty())
    }

    @Test
    fun `graph errors are reported, not thrown`() = runTest {
        val unauthorized = FakeApi(result = { response() }, graphResult = { throw HttpException(Response.error<Any>(401, "".toResponseBody())) })
        assertEquals(GraphResult.Unauthorized, GlucoseRepositoryImpl(unauthorized, dao, signedIn, selection).loadGraph())

        val offline = FakeApi(result = { response() }, graphResult = { throw IOException() })
        assertEquals(GraphResult.NetworkError, GlucoseRepositoryImpl(offline, dao, signedIn, selection).loadGraph())

        val empty = FakeApi(result = { response() }, graphResult = { graph(latestAt = null) })
        assertEquals(GraphResult.NoData, GlucoseRepositoryImpl(empty, dao, signedIn, selection).loadGraph())
    }

    @Test
    fun `graph is not requested when signed out`() = runTest {
        val api = FakeApi(result = { response() }, graphResult = { graph(now) })
        val result = GlucoseRepositoryImpl(api, dao, FakeSessionRepository(SessionState.SignedOut), selection).loadGraph()
        assertEquals(GraphResult.NotSignedIn, result)
        assertTrue(api.graphRequests.isEmpty())
    }

    @Test
    fun `status 920 signs out with the app-version reason instead of backing off`() = runTest {
        val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
        val repo = GlucoseRepositoryImpl(FakeApi { ConnectionsResponse(status = 920) }, dao, session, selection)

        assertEquals(RefreshResult.NotSignedIn, repo.refresh())
        assertTrue(session.cleared)
        assertEquals(com.kent1ukr.glucochart.core.domain.model.SignOutReason.APP_VERSION_TOO_OLD, session.signOutReason.value)
    }
}
