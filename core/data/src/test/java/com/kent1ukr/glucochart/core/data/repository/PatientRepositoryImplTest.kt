package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.LogbookResponse
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.testing.FakeAlertSink
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class PatientRepositoryImplTest {

    private class FakeApi(var result: () -> ConnectionsResponse) : ConnectionsApi {
        var calls = 0
        override suspend fun connections(): ConnectionsResponse { calls++; return result() }
        override suspend fun graph(patientId: String): GraphResponse = error("not expected")
        override suspend fun logbook(patientId: String): LogbookResponse = error("not expected")
    }

    private val dao = FakePatientDao()
    private val sink = FakeAlertSink()
    private val connections = ConnectionsResponse(
        status = 0,
        data = listOf(
            ConnectionDto(patientId = "p1", firstName = "Anna", lastName = "Smith"),
            ConnectionDto(patientId = "p2", firstName = "Bob", lastName = null),
        ),
    )

    private fun repo(api: ConnectionsApi = FakeApi { connections }, signedIn: Boolean = true) = PatientRepositoryImpl(
        api, dao, PatientSelection(dao, sink),
        FakeSessionRepository(if (signedIn) SessionState.SignedIn(testUser()) else SessionState.SignedOut),
    )

    @Test
    fun `refresh caches the list in order and selects the first patient`() = runTest {
        val repo = repo()

        assertTrue(repo.refresh())

        assertEquals(listOf(Patient("p1", "Anna", "Smith"), Patient("p2", "Bob", null)), repo.patients.first())
        assertEquals("Anna Smith", repo.selected.first()?.displayName)
    }

    @Test
    fun `refresh keeps an existing choice`() = runTest {
        dao.selected.value = "p2"
        repo().refresh()
        assertEquals("p2", dao.selected.value)
    }

    @Test
    fun `failures keep the cached list`() = runTest {
        val repo = repo()
        repo.refresh()

        assertFalse(repo(FakeApi { throw IOException() }).refresh())
        assertFalse(repo(FakeApi { connections.copy(status = 4) }).refresh())
        assertEquals(2, repo.patients.first().size)
    }

    @Test
    fun `nothing is requested while signed out`() = runTest {
        val api = FakeApi { connections }
        assertFalse(repo(api, signedIn = false).refresh())
        assertEquals(0, api.calls)
    }

    @Test
    fun `switching deletes the previous patient's readings and alarms`() = runTest {
        var readingsDeleted = false
        dao.onDeleteReadings = { readingsDeleted = true }
        val repo = repo()
        repo.refresh()

        assertTrue(repo.select("p2"))

        assertEquals("p2", dao.selected.value)
        assertTrue(readingsDeleted)
        assertEquals(1, sink.clears)
    }

    @Test
    fun `when nobody shares any more, the choice, its readings and alarms are cleared`() = runTest {
        var readingsDeleted = false
        dao.onDeleteReadings = { readingsDeleted = true }
        repo().refresh()
        dao.seenUntil = 1L

        assertTrue(repo(FakeApi { connections.copy(data = emptyList()) }).refresh())

        assertNull(dao.selected.value)
        assertTrue(readingsDeleted)
        assertNull(dao.seenUntil)
        assertEquals(1, sink.clears)
        assertTrue(repo().patients.first().isEmpty())
    }

    @Test
    fun `an empty list with nothing chosen changes nothing`() = runTest {
        var readingsDeleted = false
        dao.onDeleteReadings = { readingsDeleted = true }

        repo(FakeApi { connections.copy(data = emptyList()) }).refresh()

        assertNull(dao.selected.value)
        assertFalse(readingsDeleted)
        assertEquals(0, sink.clears)
    }

    @Test
    fun `selecting the current patient changes nothing`() = runTest {
        var readingsDeleted = false
        dao.onDeleteReadings = { readingsDeleted = true }
        val repo = repo()
        repo.refresh()

        assertFalse(repo.select("p1"))
        assertFalse(readingsDeleted)
        assertEquals(0, sink.clears)
    }

    @Test
    fun `display name falls back to what is known`() {
        assertEquals("Bob", Patient("p2", "Bob", null).displayName)
        assertEquals("p3", Patient("p3", " ", null).displayName)
    }
}
