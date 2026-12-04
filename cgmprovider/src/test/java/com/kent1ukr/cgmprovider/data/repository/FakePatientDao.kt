package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.data.local.dao.PatientDao
import com.kent1ukr.cgmprovider.data.local.entity.PatientEntity
import kotlinx.coroutines.flow.MutableStateFlow

/** The real transaction methods run on top of these in-memory primitives. */
class FakePatientDao(selected: String? = null) : PatientDao() {
    val rows = MutableStateFlow<List<PatientEntity>>(emptyList())
    val selected = MutableStateFlow(selected)
    var onDeleteReadings: () -> Unit = {}

    override fun observeAll() = rows
    override fun observeSelectedId() = selected
    override suspend fun selectedId() = selected.value
    override suspend fun setSelectedId(id: String) { selected.value = id }
    override suspend fun deletePatients() { rows.value = emptyList() }
    override suspend fun insertPatients(patients: List<PatientEntity>) { rows.value += patients }
    override suspend fun deleteReadings() = onDeleteReadings()
}
