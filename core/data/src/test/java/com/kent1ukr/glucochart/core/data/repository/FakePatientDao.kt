package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import kotlinx.coroutines.flow.MutableStateFlow

/** The real transaction methods run on top of these in-memory primitives. */
class FakePatientDao(selected: String? = null) : PatientDao() {
    val rows = MutableStateFlow<List<PatientEntity>>(emptyList())
    val selected = MutableStateFlow(selected)
    var onDeleteReadings: () -> Unit = {}
    var seen: String? = null

    override fun observeAll() = rows
    override fun observeSelectedId() = selected
    override suspend fun selectedId() = selected.value
    override suspend fun selectedPatient() = rows.value.firstOrNull { it.id == selected.value }
    override suspend fun setSelectedId(id: String) { selected.value = id }
    override suspend fun clearSelectedId() { selected.value = null }
    override suspend fun deletePatients() { rows.value = emptyList() }
    override suspend fun insertPatients(patients: List<PatientEntity>) { rows.value += patients }
    override suspend fun deleteReadings() = onDeleteReadings()
    override suspend fun logbookSeen() = seen
    override suspend fun updateLogbookSeen(patientId: String, seen: String): Int {
        if (selected.value != patientId) return 0
        this.seen = seen
        return 1
    }
    override suspend fun resetLogbookSeen() { seen = null }
}
