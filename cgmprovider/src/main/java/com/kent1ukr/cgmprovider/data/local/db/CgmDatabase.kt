package com.kent1ukr.cgmprovider.data.local.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.kent1ukr.cgmprovider.data.local.dao.SessionDao
import com.kent1ukr.cgmprovider.data.local.entity.SessionEntity
import com.kent1ukr.cgmprovider.data.local.entity.UserEntity

// Schemas are exported to cgmprovider/schemas (commit them; they're needed to write migrations).
@Database(
    entities = [UserEntity::class, SessionEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class CgmDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        const val NAME = "cgm.db"
    }
}
