package com.kent1ukr.cgm.core.data.local.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.kent1ukr.cgm.core.data.local.dao.GlucoseDao
import com.kent1ukr.cgm.core.data.local.dao.PatientDao
import com.kent1ukr.cgm.core.data.local.dao.SessionDao
import com.kent1ukr.cgm.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgm.core.data.local.entity.PatientEntity
import com.kent1ukr.cgm.core.data.local.entity.SessionEntity
import com.kent1ukr.cgm.core.data.local.entity.UserEntity

// Schemas are exported to core/data/schemas; commit them, they're needed to write migrations.
// Until the first public release, schema changes edit version 1 in place (reinstall the app on
// test devices afterwards); from then on, every change bumps the version and adds a migration.
@Database(
    entities = [UserEntity::class, SessionEntity::class, GlucoseReadingEntity::class, PatientEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class CgmDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun glucoseDao(): GlucoseDao
    abstract fun patientDao(): PatientDao

    companion object {
        const val NAME = "cgm.db"
    }
}
