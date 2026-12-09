package com.kent1ukr.glucochart.core.testing

import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.glucochart.core.data.local.entity.PatientEntity
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

// Room can't open a database on the JVM. The apps' Koin graph tests put these in place of the
// real DAOs; the graph with Room is checked on device.

class NoOpSessionDao : SessionDao() {
    override suspend fun getSession(): SessionEntity? = null
    override suspend fun getUser(id: String): UserEntity? = null
    override suspend fun upsertUser(user: UserEntity) = Unit
    override suspend fun upsertSession(session: SessionEntity) = Unit
    override suspend fun deleteSessions() = Unit
    override suspend fun deleteUsers() = Unit
    override suspend fun deleteReadings() = Unit
    override suspend fun deletePatients() = Unit
    override suspend fun updateToken(encryptedToken: String, expiresAtEpochSeconds: Long?) = Unit
    override suspend fun updateRegion(region: String?) = Unit
}

class NoOpPatientDao : PatientDao() {
    override fun observeAll(): Flow<List<PatientEntity>> = flowOf(emptyList())
    override fun observeSelectedId(): Flow<String?> = flowOf(null)
    override suspend fun selectedId(): String? = null
    override suspend fun selectedPatient(): PatientEntity? = null
    override suspend fun setSelectedId(id: String) = Unit
    override suspend fun clearSelectedId() = Unit
    override suspend fun deletePatients() = Unit
    override suspend fun insertPatients(patients: List<PatientEntity>) = Unit
    override suspend fun deleteReadings() = Unit
    override suspend fun logbookSeenUntil(): Long? = null
    override suspend fun updateLogbookSeenUntil(patientId: String, millis: Long) = 0
    override suspend fun resetLogbookSeenUntil() = Unit
}

class NoOpGlucoseDao : GlucoseDao {
    override suspend fun upsertAll(readings: List<GlucoseReadingEntity>) = Unit
    override suspend fun readingsSince(patientId: String, sinceMillis: Long): List<GlucoseReadingEntity> = emptyList()
    override suspend fun latest(): GlucoseReadingEntity? = null
    override fun observeLatest(): Flow<GlucoseReadingEntity?> = flowOf(null)
    override suspend fun deleteOlderThan(cutoffMillis: Long) = Unit
}
