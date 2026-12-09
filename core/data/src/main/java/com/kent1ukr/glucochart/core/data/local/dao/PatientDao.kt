package com.kent1ukr.glucochart.core.data.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Transaction
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class PatientDao {

    @Query("SELECT * FROM patient ORDER BY position")
    abstract fun observeAll(): Flow<List<PatientEntity>>

    @Query("SELECT selectedPatientId FROM session LIMIT 1")
    abstract fun observeSelectedId(): Flow<String?>

    @Query("SELECT selectedPatientId FROM session LIMIT 1")
    abstract suspend fun selectedId(): String?

    @Query("SELECT patient.* FROM patient JOIN session ON patient.id = session.selectedPatientId LIMIT 1")
    abstract suspend fun selectedPatient(): PatientEntity?

    @Query("UPDATE session SET selectedPatientId = :id")
    abstract suspend fun setSelectedId(id: String)

    @Query("UPDATE session SET selectedPatientId = NULL")
    abstract suspend fun clearSelectedId()

    @Query("DELETE FROM patient")
    abstract suspend fun deletePatients()

    @Insert
    abstract suspend fun insertPatients(patients: List<PatientEntity>)

    @Query("DELETE FROM glucose_reading")
    abstract suspend fun deleteReadings()

    @Query("SELECT logbookSeenUntilMillis FROM session LIMIT 1")
    abstract suspend fun logbookSeenUntil(): Long?

    /** Returns 0 (nothing written) if another patient was selected meanwhile. */
    @Query("UPDATE session SET logbookSeenUntilMillis = :millis WHERE selectedPatientId = :patientId")
    abstract suspend fun updateLogbookSeenUntil(patientId: String, millis: Long): Int

    @Query("UPDATE session SET logbookSeenUntilMillis = NULL")
    abstract suspend fun resetLogbookSeenUntil()

    @Transaction
    open suspend fun replacePatients(patients: List<PatientEntity>) {
        deletePatients()
        insertPatients(patients)
    }

    /**
     * Returns false if [id] was already selected. Readings are deleted together with the switch,
     * so the previous patient's value is never shown under the new patient's name.
     */
    @Transaction
    open suspend fun select(id: String): Boolean {
        val current = selectedId()
        if (current == id) return false
        if (current != null) deleteReadings()
        // The new patient's logbook starts with a fresh baseline instead of alarming for history.
        resetLogbookSeenUntil()
        setSelectedId(id)
        return true
    }

    /**
     * Keeps the stored choice while that patient is still in [available]; otherwise (nothing chosen
     * yet, or they stopped sharing) the first one is selected. When nobody shares any more, the
     * choice and its readings are cleared, so no old value is shown or alarmed about. Returns the
     * selected id.
     */
    @Transaction
    open suspend fun selectDefault(available: List<String>): String? {
        val current = selectedId()
        if (current != null && current in available) return current
        val first = available.firstOrNull()
        if (first == null) {
            if (current != null) {
                deleteReadings()
                resetLogbookSeenUntil()
                clearSelectedId()
            }
            return null
        }
        select(first)
        return first
    }
}
