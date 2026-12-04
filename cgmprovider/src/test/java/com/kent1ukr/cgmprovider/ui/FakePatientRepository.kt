package com.kent1ukr.cgmprovider.ui

import com.kent1ukr.cgmprovider.data.repository.PatientRepository
import com.kent1ukr.cgmprovider.domain.model.Patient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

class FakePatientRepository(
    patients: List<Patient> = emptyList(),
    selectedId: String? = null,
) : PatientRepository {
    override val patients = MutableStateFlow(patients)
    override val selectedId = MutableStateFlow(selectedId)
    override val selected = combine(this.patients, this.selectedId) { list, id -> list.firstOrNull { it.id == id } }

    var refreshResult = CompletableDeferred<Boolean>()
    val selections = mutableListOf<String>()

    override suspend fun refresh(): Boolean = refreshResult.await()

    override suspend fun select(id: String): Boolean {
        selections += id
        if (selectedId.value == id) return false
        selectedId.value = id
        return true
    }
}
