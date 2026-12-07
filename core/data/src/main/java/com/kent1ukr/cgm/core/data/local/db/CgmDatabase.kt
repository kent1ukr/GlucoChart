package com.kent1ukr.cgm.core.data.local.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.kent1ukr.cgm.core.data.local.dao.GlucoseDao
import com.kent1ukr.cgm.core.data.local.dao.PatientDao
import com.kent1ukr.cgm.core.data.local.dao.SessionDao
import com.kent1ukr.cgm.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgm.core.data.local.entity.PatientEntity
import com.kent1ukr.cgm.core.data.local.entity.SessionEntity
import com.kent1ukr.cgm.core.data.local.entity.UserEntity

// Schemas are exported to cgmprovider/schemas (commit them; they're needed to write migrations).
@Database(
    entities = [UserEntity::class, SessionEntity::class, GlucoseReadingEntity::class, PatientEntity::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class CgmDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun glucoseDao(): GlucoseDao
    abstract fun patientDao(): PatientDao

    companion object {
        const val NAME = "cgm.db"
    }
}
