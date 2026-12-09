package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionDto
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink

/**
 * Which patient's data is shown. Shared by [GlucoseRepositoryImpl] and [PatientRepositoryImpl],
 * since both receive the connections list.
 */
class PatientSelection(
    private val dao: PatientDao,
    private val alertSink: GlucoseAlertSink,
) {
    suspend fun selectedId(): String? = dao.selectedId()

    suspend fun selectedPatient(): PatientEntity? = dao.selectedPatient()

    /** Caches [connections] and returns the selected patient's id (the first patient by default). */
    suspend fun update(connections: List<ConnectionDto>): String? {
        val patients = connections.mapNotNull { connection ->
            connection.patientId?.let { PatientEntity(
                    id = it,
                    firstName = connection.firstName,
                    lastName = connection.lastName,
                    position = 0,
                    targetLowMgDl = connection.targetLow,
                    targetHighMgDl = connection.targetHigh,
                ) }
        }.distinctBy { it.id }.mapIndexed { i, patient -> patient.copy(position = i) }
        dao.replacePatients(patients)
        val before = dao.selectedId()
        val selected = dao.selectDefault(patients.map { it.id })
        if (before != null && selected != before) clearAlerts()
        return selected
    }

    /** Returns false if [id] was already selected. */
    suspend fun select(id: String): Boolean = dao.select(id).also { changed -> if (changed) clearAlerts() }

    // An alarm on screen belongs to the previous patient.
    private fun clearAlerts() = alertSink.clearAll()
}
