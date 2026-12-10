package com.kent1ukr.glucochart.core.data.local

import androidx.room3.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.data.local.db.GlucoChartDatabase
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.UserEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PatientDaoDeviceTest {

    private val db = Room.inMemoryDatabaseBuilder<GlucoChartDatabase>(
        InstrumentationRegistry.getInstrumentation().targetContext
    ).build()
    private val dao = db.patientDao()
    private val sessionDao = db.sessionDao()
    private val glucoseDao = db.glucoseDao()

    private fun patient(id: String, position: Int) = PatientEntity(id, id.uppercase(), null, position)
    private fun reading(patientId: String) =
        GlucoseReadingEntity(patientId, 1_000, 100.0, 100.0, "MG_DL", "STABLE", false, false)

    @Before
    fun setUp() = runTest {
        sessionDao.replaceSession(
            UserEntity(id = "u1", firstName = "A", lastName = null, email = null, country = null, uiLanguage = null,
                uom = null, dateFormat = null, timeFormat = null, accountType = null, createdAt = null, lastLoginAt = null),
            SessionEntity(userId = "u1", encryptedToken = "x", expiresAtEpochSeconds = null, persistent = true),
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun listIsReplacedAndOrdered() = runTest {
        dao.replacePatients(listOf(patient("b", 1), patient("a", 0)))
        dao.replacePatients(listOf(patient("c", 1), patient("a", 0)))
        assertEquals(listOf("a", "c"), dao.observeAll().first().map { it.id })
    }

    @Test
    fun defaultIsFirstAndAChoiceIsKept() = runTest {
        assertNull(dao.selectedId())
        assertEquals("a", dao.selectDefault(listOf("a", "b")))
        dao.select("b")
        assertEquals("b", dao.selectDefault(listOf("a", "b")))
        assertEquals("a", dao.selectDefault(listOf("a"))) // b stopped sharing
    }

    @Test
    fun whenNobodySharesTheChoiceAndReadingsAreCleared() = runTest {
        dao.select("a")
        glucoseDao.upsertAll(listOf(reading("a")))
        dao.updateLogbookSeen("a", "5:READING")

        assertNull(dao.selectDefault(emptyList()))

        assertNull(dao.selectedId())
        assertNull(glucoseDao.latest())
        assertNull(dao.logbookSeen())
        assertEquals("a", dao.selectDefault(listOf("a"))) // sharing again
    }

    @Test
    fun switchingDeletesReadingsButTheFirstChoiceDoesNot() = runTest {
        glucoseDao.upsertAll(listOf(reading("a")))
        assertTrue(dao.select("a"))
        assertEquals("a", glucoseDao.latest()?.patientId)

        assertFalse(dao.select("a"))
        assertTrue(dao.select("b"))
        assertNull(glucoseDao.latest())
        assertEquals("b", dao.observeSelectedId().first())
    }

    @Test
    fun selectedPatientCarriesTheTargets() = runTest {
        dao.replacePatients(listOf(patient("a", 0), patient("b", 1).copy(targetLowMgDl = 70.0, targetHighMgDl = 180.0)))
        assertNull(dao.selectedPatient())
        dao.select("b")
        val selected = dao.selectedPatient()!!
        assertEquals("b", selected.id)
        assertEquals(180.0, selected.targetHighMgDl!!, 0.0)
    }

    @Test
    fun tokenUpdateKeepsTheSelection() = runTest {
        dao.select("b")
        sessionDao.updateToken("y", 5)
        assertEquals("b", dao.selectedId())
        assertEquals("y", sessionDao.getSession()?.encryptedToken)
    }

    @Test
    fun signOutClearsPatientsAndSelection() = runTest {
        dao.replacePatients(listOf(patient("a", 0)))
        dao.select("a")
        sessionDao.clearAll()
        assertTrue(dao.observeAll().first().isEmpty())
        assertNull(dao.selectedId())
    }

    @Test
    fun logbookBaselineIsKeptPerPatientAndResetOnSwitch() = runTest {
        dao.select("a")
        assertEquals(1, dao.updateLogbookSeen("a", "1000:READING"))
        assertEquals("1000:READING", dao.logbookSeen())
        assertEquals(0, dao.updateLogbookSeen("b", "2000:READING")) // not the selected patient
        assertEquals("1000:READING", dao.logbookSeen())

        dao.select("b")
        assertNull(dao.logbookSeen())
    }
}
