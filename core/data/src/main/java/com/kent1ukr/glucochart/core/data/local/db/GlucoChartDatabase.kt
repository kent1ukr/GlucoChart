package com.kent1ukr.glucochart.core.data.local.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.UserEntity

// Schemas are exported to core/data/schemas; commit them, they're needed to write migrations.
// 1 -> 2 adds session.region (B7a). It's a migration rather than an edit of version 1 so the test
// devices keep their sign-in (approved 2026-12-08); fold it back into version 1 before the first
// public release (B8). From that release on, every change bumps the version and adds a migration.
@Database(
    entities = [UserEntity::class, SessionEntity::class, GlucoseReadingEntity::class, PatientEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class GlucoChartDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun glucoseDao(): GlucoseDao
    abstract fun patientDao(): PatientDao

    companion object {
        const val NAME = "glucochart.db"
    }
}
