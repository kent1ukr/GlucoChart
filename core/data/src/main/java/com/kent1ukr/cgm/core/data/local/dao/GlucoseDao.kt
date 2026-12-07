package com.kent1ukr.cgm.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.kent1ukr.cgm.core.data.local.entity.GlucoseReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GlucoseDao {

    @Upsert
    suspend fun upsert(reading: GlucoseReadingEntity)

    @Upsert
    suspend fun upsertAll(readings: List<GlucoseReadingEntity>)

    /** Oldest first. */
    @Query("SELECT * FROM glucose_reading WHERE patientId = :patientId AND timestampMillis >= :sinceMillis ORDER BY timestampMillis")
    suspend fun readingsSince(patientId: String, sinceMillis: Long): List<GlucoseReadingEntity>

    @Query("SELECT * FROM glucose_reading ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun latest(): GlucoseReadingEntity?

    @Query("SELECT * FROM glucose_reading ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatest(): Flow<GlucoseReadingEntity?>

    @Query("DELETE FROM glucose_reading WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}
