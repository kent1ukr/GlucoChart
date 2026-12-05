package com.kent1ukr.cgm.core.data.repository

import com.kent1ukr.cgm.core.data.remote.api.ConnectionsApi
import com.kent1ukr.cgm.core.data.remote.dto.response.AuthTicket
import com.kent1ukr.cgm.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.cgm.core.data.remote.dto.response.GlucoseMeasurementDto
import com.kent1ukr.cgm.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.cgm.core.data.remote.dto.response.LogbookResponse
import com.kent1ukr.cgm.core.domain.model.SessionState
import com.kent1ukr.cgm.core.testing.FakePatientRepository
import com.kent1ukr.cgm.core.testing.FakeSessionRepository
import com.kent1ukr.cgm.core.testing.testUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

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

    private fun response(vararg entries: GlucoseMeasurementDto) =
        LogbookResponse(status = 0, data = entries.toList(), ticket = AuthTicket(token = "logbook-token", expires = 1))

    @Test
    fun `loads the selected patient's logbook, newest first, and keeps the refreshed token`() = runTest {
        val api = FakeApi {
            response(entry("12/4/2026 9:00:00 AM", 1), entry("12/5/2026 9:00:00 AM", 3, 1), entry("bad", 1))
        }

        val result = LogbookRepositoryImpl(api, patients, session).load() as LogbookResult.Loaded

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
        assertEquals(LogbookResult.NoPatient, LogbookRepositoryImpl(api, noSelection, session).load())
        assertTrue(api.requests.isEmpty())
    }

    @Test
    fun `errors are reported, not thrown`() = runTest {
        fun http(code: Int): LogbookResponse = throw HttpException(Response.error<Any>(code, "".toResponseBody()))

        assertEquals(LogbookResult.Unauthorized, LogbookRepositoryImpl(FakeApi { http(401) }, patients, session).load())
        assertEquals(LogbookResult.Failed(500), LogbookRepositoryImpl(FakeApi { http(500) }, patients, session).load())
        assertEquals(LogbookResult.NetworkError, LogbookRepositoryImpl(FakeApi { throw IOException() }, patients, session).load())
        assertEquals(
            LogbookResult.Failed(4),
            LogbookRepositoryImpl(FakeApi { LogbookResponse(status = 4) }, patients, session).load(),
        )
    }

    @Test
    fun `nothing is requested while signed out`() = runTest {
        val api = FakeApi { response() }
        val result = LogbookRepositoryImpl(api, patients, FakeSessionRepository(SessionState.SignedOut)).load()
        assertEquals(LogbookResult.NotSignedIn, result)
        assertTrue(api.requests.isEmpty())
    }
}
