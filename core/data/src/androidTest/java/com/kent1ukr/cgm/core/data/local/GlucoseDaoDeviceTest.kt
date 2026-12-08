package com.kent1ukr.cgm.core.data.local

import androidx.room3.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.cgm.core.data.local.db.CgmDatabase
import com.kent1ukr.cgm.core.data.local.entity.GlucoseReadingEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlucoseDaoDeviceTest {

    private val db = Room.inMemoryDatabaseBuilder<CgmDatabase>(
        InstrumentationRegistry.getInstrumentation().targetContext
    ).build()
    private val dao = db.glucoseDao()

    private fun row(time: Long, value: Double = 100.0, patientId: String = "p1") =
        GlucoseReadingEntity(patientId, time, value, value, "MG_DL", "STABLE", false, false)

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
}
