package com.kent1ukr.cgmprovider.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.kent1ukr.cgmprovider.data.local.entity.GlucoseReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GlucoseDao {

    @Upsert
    suspend fun upsert(reading: GlucoseReadingEntity)

    @Query("SELECT * FROM glucose_reading ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun latest(): GlucoseReadingEntity?

    @Query("SELECT * FROM glucose_reading ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatest(): Flow<GlucoseReadingEntity?>

    @Query("DELETE FROM glucose_reading WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}
