package com.kent1ukr.glucochart.core.data.local.db

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Upgrades from every older schema (exported to core/data/schemas) to the current one keep the
 * sign-in and the stored data. Add a test for each new version.
 */
@RunWith(AndroidJUnit4::class)
class GlucoChartDatabaseMigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val file = instrumentation.targetContext.getDatabasePath(DB_NAME)
    private val driver = AndroidSQLiteDriver()

    @get:Rule
    val helper = MigrationTestHelper(instrumentation, file, driver, GlucoChartDatabase::class)

    @After
    fun deleteFile() {
        instrumentation.targetContext.deleteDatabase(DB_NAME)
    }

    @Test
    fun version1To2KeepsTheSessionAndHasNoRegion() = runTest {
        helper.createDatabase(1).apply {
            insertVersion1Rows()
            close()
        }

        val db = helper.runMigrationsAndValidate(2)

        db.prepare(
            "SELECT userId, encryptedToken, expiresAtEpochSeconds, persistent, selectedPatientId, " +
                "logbookSeenUntilMillis, region FROM session",
        ).use { row ->
            assertTrue(row.step())
            assertEquals("u-1", row.getText(0))
            assertEquals("encrypted", row.getText(1))
            assertEquals(1_900_000_000L, row.getLong(2))
            assertEquals(1L, row.getLong(3))
            assertEquals("p-1", row.getText(4))
            assertEquals(1_800_000_000_000L, row.getLong(5))
            assertTrue(row.isNull(6))
        }
        db.prepare("SELECT COUNT(*) FROM glucose_reading").use { row ->
            assertTrue(row.step())
            assertEquals(1L, row.getLong(0))
        }
        db.close()
    }

    @Test
    fun version2To3DropsTheOldLogbookBaselineAndKeepsTheRest() = runTest {
        helper.createDatabase(2).apply {
            insertVersion1Rows()
            execSQL("UPDATE session SET region = 'eu'")
            close()
        }

        val db = helper.runMigrationsAndValidate(3)

        db.prepare("SELECT userId, selectedPatientId, region, logbookSeen FROM session").use { row ->
            assertTrue(row.step())
            assertEquals("u-1", row.getText(0))
            assertEquals("p-1", row.getText(1))
            assertEquals("eu", row.getText(2))
            // No baseline: the next logbook check sets one without alarms.
            assertTrue(row.isNull(3))
        }
        db.close()
    }

    @Test
    fun theAppReadsADatabaseUpgradedFromVersion1() = runTest {
        helper.createDatabase(1).apply {
            insertVersion1Rows()
            close()
        }

        val database = Room.databaseBuilder<GlucoChartDatabase>(instrumentation.targetContext, file.absolutePath)
            .setDriver(driver)
            .build()
        helper.closeWhenFinished(database)

        val session = database.sessionDao().getSession()
        assertNotNull(session)
        assertEquals("u-1", session!!.userId)
        assertEquals("p-1", session.selectedPatientId)
        assertNull(session.region)
        assertNull(session.logbookSeen)
        assertEquals("u-1", database.sessionDao().getUser("u-1")?.id)
        assertEquals(listOf("p-1"), database.patientDao().observeAll().first().map { it.id })
    }

    private fun androidx.sqlite.SQLiteConnection.insertVersion1Rows() {
        execSQL("INSERT INTO user (id, firstName) VALUES ('u-1', 'Test')")
        execSQL(
            "INSERT INTO session (id, userId, encryptedToken, expiresAtEpochSeconds, persistent, " +
                "selectedPatientId, logbookSeenUntilMillis) " +
                "VALUES (0, 'u-1', 'encrypted', 1900000000, 1, 'p-1', 1800000000000)",
        )
        execSQL("INSERT INTO patient (id, firstName, position) VALUES ('p-1', 'Test', 0)")
        execSQL(
            "INSERT INTO glucose_reading (patientId, timestampMillis, valueMgDl, value, unit, trend, isHigh, isLow) " +
                "VALUES ('p-1', 1800000000000, 120.0, 6.7, 'MMOL_L', 'STABLE', 0, 0)",
        )
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}
