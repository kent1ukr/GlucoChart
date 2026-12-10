package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.AuthTicket
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.GlucoseMeasurementDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.LogbookResponse
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.alert.alertType
import com.kent1ukr.glucochart.core.testing.FakeAlertSink
import com.kent1ukr.glucochart.core.testing.FakePatientRepository
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

class LogbookRepositoryImplTest {

    private class FakeApi(var result: () -> LogbookResponse) : ConnectionsApi {
        val requests = mutableListOf<String>()
        override suspend fun connections(): ConnectionsResponse = error("not expected")
        override suspend fun graph(patientId: String): GraphResponse = error("not expected")
        override suspend fun logbook(patientId: String): LogbookResponse { requests += patientId; return result() }
    }

    private fun entry(time: String, type: Int, alarmType: Int? = null) = GlucoseMeasurementDto(
        factoryTimestamp = time, valueInMgPerDl = 100.0, glucoseUnits = 1, value = 100.0, type = type, alarmType = alarmType,
    )

    private val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
    private val patients = FakePatientRepository(selectedId = "p2").apply { refreshResult.complete(true) }

    private val patientDao = FakePatientDao(selected = "p2")
    private val sink = FakeAlertSink()
    private fun repo(api: ConnectionsApi) = LogbookRepositoryImpl(api, patients, session, patientDao, sink)

    private fun response(vararg entries: GlucoseMeasurementDto) =
        LogbookResponse(status = 0, data = entries.toList(), ticket = AuthTicket(token = "logbook-token", expires = 1))

    @Test
    fun `loads the selected patient's logbook, newest first, and keeps the refreshed token`() = runTest {
        val api = FakeApi {
            response(entry("12/4/2026 9:00:00 AM", 1), entry("12/5/2026 9:00:00 AM", 3, 1), entry("bad", 1))
        }

        val result = repo(api).load() as LogbookResult.Loaded

        assertEquals(listOf("p2"), api.requests)
        assertEquals(2, result.entries.size) // the unparseable entry is skipped
        assertTrue(result.entries[0].reading.timestampMillis > result.entries[1].reading.timestampMillis)
        assertEquals("logbook-token", session.updatedToken)
    }

    @Test
    fun `fetches the patient list first when nothing is selected yet`() = runTest {
        val noSelection = FakePatientRepository().apply { refreshResult = CompletableDeferred(true) }
        val api = FakeApi { response() }
        // The fake's refresh doesn't select anyone, so there is no patient to load.
        assertEquals(LogbookResult.NoPatient, LogbookRepositoryImpl(api, noSelection, session, patientDao, sink).load())
        assertTrue(api.requests.isEmpty())
    }

    @Test
    fun `errors are reported, not thrown`() = runTest {
        fun http(code: Int): LogbookResponse = throw HttpException(Response.error<Any>(code, "".toResponseBody()))

        assertEquals(LogbookResult.Unauthorized, repo(FakeApi { http(401) }).load())
        assertEquals(LogbookResult.Failed(500), repo(FakeApi { http(500) }).load())
        assertEquals(LogbookResult.NetworkError, repo(FakeApi { throw IOException() }).load())
        assertEquals(
            LogbookResult.Failed(4),
            repo(FakeApi { LogbookResponse(status = 4) }).load(),
        )
    }

    @Test
    fun `nothing is requested while signed out`() = runTest {
        val api = FakeApi { response() }
        val result = LogbookRepositoryImpl(api, patients, FakeSessionRepository(SessionState.SignedOut), patientDao, sink).load()
        assertEquals(LogbookResult.NotSignedIn, result)
        assertTrue(api.requests.isEmpty())
    }

    // --- alerts ---

    private fun apiTime(instant: Instant) =
        DateTimeFormatter.ofPattern("M/d/yyyy h:mm:ss a", Locale.US).withZone(ZoneOffset.UTC).format(instant)

    private fun minutesAgo(minutes: Long): String = apiTime(Instant.now().minusSeconds(minutes * 60))

    @Test
    fun `first check is a silent baseline, later entries alarm once with their type`() = runTest {
        var entries = listOf(entry(minutesAgo(5), 1))
        val repo = repo(FakeApi { response(*entries.toTypedArray()) })

        assertTrue(repo.checkForNewEntries().isEmpty())
        assertTrue(sink.alerts.isEmpty())

        entries = listOf(entry(minutesAgo(1), 3, 1), entry(minutesAgo(2), 3, 2), entry(minutesAgo(3), 1)) + entries
        assertEquals(3, repo.checkForNewEntries().size)
        assertEquals(
            listOf(GlucoseAlertType.NORMAL, GlucoseAlertType.HIGH, GlucoseAlertType.LOW),
            sink.alerts.map { it.first },
        )

        assertTrue(repo.checkForNewEntries().isEmpty()) // nothing new
        assertEquals(3, sink.alerts.size)
    }

    @Test
    fun `errors don't move the baseline`() = runTest {
        patientDao.seen = ""
        var fail = true
        val repo = repo(FakeApi { if (fail) throw IOException() else response(entry(minutesAgo(1), 1)) })

        assertTrue(repo.checkForNewEntries().isEmpty())
        assertEquals("", patientDao.seen)

        fail = false
        assertEquals(1, repo.checkForNewEntries().size)
    }

    @Test
    fun `a patient switch during the request announces nothing`() = runTest {
        patientDao.seen = ""
        val api = FakeApi {
            patientDao.selected.value = "other" // switched while the request ran
            response(entry(minutesAgo(1), 3, 1))
        }

        assertTrue(repo(api).checkForNewEntries().isEmpty())
        assertTrue(sink.alerts.isEmpty())
        assertEquals("", patientDao.seen)
    }

    @Test
    fun `an alarm uploaded late, older than an entry already seen, still alarms`() = runTest {
        var entries = listOf(entry(minutesAgo(1), 1))
        val repo = repo(FakeApi { response(*entries.toTypedArray()) })
        assertTrue(repo.checkForNewEntries().isEmpty()) // baseline

        entries = entries + entry(minutesAgo(4), 3, 1)
        assertEquals(listOf(GlucoseAlertType.LOW), repo.checkForNewEntries().map { it.kind.alertType() })
        assertTrue(repo.checkForNewEntries().isEmpty())
    }

    @Test
    fun `an unreadable stored set sets a new baseline instead of alarming`() = runTest {
        patientDao.seen = "garbage"
        val repo = repo(FakeApi { response(entry(minutesAgo(1), 3, 2)) })

        assertTrue(repo.checkForNewEntries().isEmpty())
        assertTrue(sink.alerts.isEmpty())
    }
}
