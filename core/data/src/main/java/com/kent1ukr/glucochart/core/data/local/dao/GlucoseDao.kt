package com.kent1ukr.glucochart.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GlucoseDao {

    @Upsert
    suspend fun upsertAll(readings: List<GlucoseReadingEntity>)

    /** Oldest first. */
    @Query("SELECT * FROM glucose_reading WHERE patientId = :patientId AND timestampMillis >= :sinceMillis ORDER BY timestampMillis")
    suspend fun readingsSince(patientId: String, sinceMillis: Long): List<GlucoseReadingEntity>

    /**
     * The selected patient's newest reading. Readings of other patients are deleted on a switch
     * anyway; filtering here keeps this right even if one is left behind. The Flow version also
     * re-emits when the selection changes, because Room tracks both tables.
     */
    @Query(LATEST_FOR_SELECTED)
    suspend fun latest(): GlucoseReadingEntity?

    @Query(LATEST_FOR_SELECTED)
    fun observeLatest(): Flow<GlucoseReadingEntity?>

    @Query("DELETE FROM glucose_reading WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}

private const val LATEST_FOR_SELECTED =
    "SELECT g.* FROM glucose_reading g JOIN session s ON g.patientId = s.selectedPatientId " +
        "ORDER BY g.timestampMillis DESC LIMIT 1"
