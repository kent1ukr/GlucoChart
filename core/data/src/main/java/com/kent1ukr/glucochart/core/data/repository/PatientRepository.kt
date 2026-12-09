package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.domain.model.Patient
import kotlinx.coroutines.flow.Flow

interface PatientRepository {
    val patients: Flow<List<Patient>>

    val selectedId: Flow<String?>

    val selected: Flow<Patient?>

    /** Fetches the patient list; returns false if it couldn't be loaded. */
    suspend fun refresh(): Boolean

    /** Returns false if [id] was already selected. */
    suspend fun select(id: String): Boolean
}
