package com.kent1ukr.cgmprovider.data.local.db

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.kent1ukr.cgmprovider.data.local.dao.GlucoseDao
import com.kent1ukr.cgmprovider.data.local.dao.SessionDao
import com.kent1ukr.cgmprovider.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgmprovider.data.local.entity.SessionEntity
import com.kent1ukr.cgmprovider.data.local.entity.UserEntity

// Schemas are exported to cgmprovider/schemas (commit them; they're needed to write migrations).
@Database(
    entities = [UserEntity::class, SessionEntity::class, GlucoseReadingEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // adds glucose_reading
    ],
)
abstract class CgmDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun glucoseDao(): GlucoseDao

    companion object {
        const val NAME = "cgm.db"
    }
}
