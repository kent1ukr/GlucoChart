package com.kent1ukr.glucochart.core.data.local.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.DeleteColumn
import androidx.room3.RoomDatabase
import androidx.room3.migration.AutoMigrationSpec
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.UserEntity

// Schemas are exported to core/data/schemas; commit them, they're needed to write migrations.
// 1 -> 2 adds session.region (B7a); 2 -> 3 replaces session.logbookSeenUntilMillis with
// session.logbookSeen (E1). They're migrations rather than edits of version 1 so the test devices
// keep their sign-in (approved 2026-12-08); fold them back into version 1 before the first public
// release unless real users already have them. From that release on, every change bumps the
// version and adds a migration, with a test in GlucoChartDatabaseMigrationTest.
@Database(
    entities = [UserEntity::class, SessionEntity::class, GlucoseReadingEntity::class, PatientEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3, spec = GlucoChartDatabase.LogbookSeenEntries::class),
    ],
)
abstract class GlucoChartDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun glucoseDao(): GlucoseDao
    abstract fun patientDao(): PatientDao

    /**
     * The logbook baseline was one timestamp; now it's the set of seen entries. The old value is
     * dropped: the first check after the upgrade sets a new baseline without alarms.
     */
    @DeleteColumn(tableName = "session", columnName = "logbookSeenUntilMillis")
    class LogbookSeenEntries : AutoMigrationSpec

    companion object {
        const val NAME = "glucochart.db"
    }
}
