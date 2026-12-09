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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlucoseDaoDeviceTest {

    private val db = Room.inMemoryDatabaseBuilder<GlucoChartDatabase>(
        InstrumentationRegistry.getInstrumentation().targetContext
    ).build()
    private val dao = db.glucoseDao()

    private fun row(time: Long, value: Double = 100.0, patientId: String = "p1") =
        GlucoseReadingEntity(patientId, time, value, value, "MG_DL", "STABLE", false, false)

    @Before
    fun setUp() = runTest {
        db.sessionDao().replaceSession(
            UserEntity(id = "u1", firstName = "A", lastName = null, email = null, country = null, uiLanguage = null,
                uom = null, dateFormat = null, timeFormat = null, accountType = null, createdAt = null, lastLoginAt = null),
            SessionEntity(userId = "u1", encryptedToken = "x", expiresAtEpochSeconds = null, persistent = true,
                selectedPatientId = "p1"),
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun latestIsNewestAndUpsertReplacesSameTimestamp() = runTest {
        dao.upsertAll(listOf(row(1_000)))
        dao.upsertAll(listOf(row(3_000)))
        dao.upsertAll(listOf(row(2_000)))
        dao.upsertAll(listOf(row(3_000, value = 150.0)))

        assertEquals(3_000L, dao.latest()?.timestampMillis)
        assertEquals(150.0, dao.observeLatest().first()?.valueMgDl ?: 0.0, 0.0)
    }

    @Test
    fun deleteOlderThanKeepsRecentRows() = runTest {
        dao.upsertAll(listOf(row(1_000)))
        dao.upsertAll(listOf(row(5_000)))
        dao.deleteOlderThan(2_000)
        assertEquals(5_000L, dao.latest()?.timestampMillis)
        dao.deleteOlderThan(10_000)
        assertEquals(null, dao.latest())
    }

    @Test
    fun readingsSinceIsOnePatientOldestFirst() = runTest {
        dao.upsertAll(listOf(row(3_000), row(1_000), row(2_000), row(2_500, patientId = "p2")))
        assertEquals(listOf(2_000L, 3_000L), dao.readingsSince("p1", 2_000).map { it.timestampMillis })
    }

    @Test
    fun latestFollowsTheSelectedPatient() = runTest {
        db.patientDao().replacePatients(listOf(PatientEntity("p1", "A", null, 0), PatientEntity("p2", "B", null, 1)))
        dao.upsertAll(listOf(row(1_000), row(5_000, patientId = "p2")))
        assertEquals("p1", dao.latest()?.patientId)
        assertEquals(1_000L, dao.observeLatest().first()?.timestampMillis)

        // Directly, not select(): select() deletes readings, which would hide what the query does.
        db.patientDao().setSelectedId("p2")
        assertEquals("p2", dao.latest()?.patientId)
        assertEquals(5_000L, dao.observeLatest().first()?.timestampMillis)
    }

    @Test
    fun latestIsNullWithoutSession() = runTest {
        dao.upsertAll(listOf(row(1_000)))
        db.sessionDao().deleteSessions()
        assertNull(dao.latest())
    }
}
