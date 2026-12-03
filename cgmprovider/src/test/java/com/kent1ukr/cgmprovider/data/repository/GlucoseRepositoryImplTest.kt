package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.data.local.dao.GlucoseDao
import com.kent1ukr.cgmprovider.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgmprovider.data.remote.api.ConnectionsApi
import com.kent1ukr.cgmprovider.data.remote.dto.response.AuthTicket
import com.kent1ukr.cgmprovider.data.remote.dto.response.ConnectionDto
import com.kent1ukr.cgmprovider.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.cgmprovider.data.remote.dto.response.GlucoseMeasurementDto
import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertType
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.domain.model.SessionState
import com.kent1ukr.cgmprovider.ui.FakeSessionRepository
import com.kent1ukr.cgmprovider.ui.testUser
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

    private class FakeApi(var result: () -> ConnectionsResponse) : ConnectionsApi {
        var calls = 0
        override suspend fun connections(): ConnectionsResponse { calls++; return result() }
    }

    private class InMemoryDao : GlucoseDao {
        val rows = MutableStateFlow<List<GlucoseReadingEntity>>(emptyList())
        override suspend fun upsert(reading: GlucoseReadingEntity) {
            rows.value = rows.value.filterNot {
                it.patientId == reading.patientId && it.timestampMillis == reading.timestampMillis
            } + reading
        }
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

    private class FakeSink : GlucoseAlertSink {
        val raised = mutableListOf<GlucoseAlertType>()
        val cleared = mutableListOf<GlucoseAlertType>()
        override fun raise(type: GlucoseAlertType, reading: GlucoseReading) { raised += type }
        override fun clear(type: GlucoseAlertType) { cleared += type }
    }

    private val signedIn = FakeSessionRepository(SessionState.SignedIn(testUser()))
    private val dao = InMemoryDao()
    private val sink = FakeSink()

    @Test
    fun `stores the latest reading and the refreshed token`() = runTest {
        val repo = GlucoseRepositoryImpl(FakeApi { response() }, dao, signedIn, sink)

        val result = repo.refresh()

        assertTrue(result is RefreshResult.Updated)
        assertEquals(120.0, repo.latestOnce()!!.valueMgDl, 0.0)
        assertEquals("refreshed", signedIn.updatedToken)
    }

    @Test
    fun `does not call the API when signed out`() = runTest {
        val api = FakeApi { response() }
        val result = GlucoseRepositoryImpl(api, dao, FakeSessionRepository(SessionState.SignedOut), sink).refresh()
        assertEquals(RefreshResult.NotSignedIn, result)
        assertEquals(0, api.calls)
    }

    @Test
    fun `no measurement means NoData`() = runTest {
        val result = GlucoseRepositoryImpl(FakeApi { response(measurementAt = null) }, dao, signedIn, sink).refresh()
        assertEquals(RefreshResult.NoData, result)
        assertNull(dao.latest())
    }

    @Test
    fun `errors are reported, not thrown`() = runTest {
        fun http(code: Int): ConnectionsResponse =
            throw HttpException(Response.error<Any>(code, "".toResponseBody()))

        assertEquals(RefreshResult.Unauthorized, GlucoseRepositoryImpl(FakeApi { http(401) }, dao, signedIn, sink).refresh())
        assertEquals(RefreshResult.Failed(500), GlucoseRepositoryImpl(FakeApi { http(500) }, dao, signedIn, sink).refresh())
        assertEquals(RefreshResult.NetworkError, GlucoseRepositoryImpl(FakeApi { throw IOException() }, dao, signedIn, sink).refresh())
        assertEquals(RefreshResult.Failed(4), GlucoseRepositoryImpl(FakeApi { response(status = 4) }, dao, signedIn, sink).refresh())
    }

    @Test
    fun `history older than 24 hours is pruned`() = runTest {
        val api = FakeApi { response(measurementAt = now.minusSeconds(25 * 3600)) }
        val repo = GlucoseRepositoryImpl(api, dao, signedIn, sink)
        repo.refresh()
        api.result = { response(measurementAt = now.minusSeconds(60)) }
        repo.refresh()
        assertEquals(1, dao.rows.value.size)
    }

    @Test
    fun `alarm only when a flag changes from false to true`() = runTest {
        var minute = 0L
        var high = false
        val repo = GlucoseRepositoryImpl(
            FakeApi { response(measurementAt = now.plusSeconds(60 * minute++), isHigh = high) }, dao, signedIn, sink,
        )

        repo.refresh() // first reading: nothing to compare with
        high = true
        repo.refresh() // normal -> high
        repo.refresh() // still high
        high = false
        repo.refresh() // back to normal
        high = true
        repo.refresh() // high again

        assertEquals(listOf(GlucoseAlertType.HIGH, GlucoseAlertType.HIGH), sink.raised)
        assertTrue(GlucoseAlertType.HIGH in sink.cleared)
    }

    @Test
    fun `first reading after sign-in never alarms, even when high`() = runTest {
        GlucoseRepositoryImpl(FakeApi { response(isHigh = true) }, dao, signedIn, sink).refresh()
        assertTrue(sink.raised.isEmpty())
    }

    @Test
    fun `fetching the same measurement again doesn't alarm`() = runTest {
        var high = false
        val repo = GlucoseRepositoryImpl(FakeApi { response(isHigh = high) }, dao, signedIn, sink)
        repo.refresh()
        high = true // same timestamp, different flag: still the same measurement
        repo.refresh()
        assertTrue(sink.raised.isEmpty())
    }
}
