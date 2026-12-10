package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.entity.toDomain
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.domain.model.SessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class PatientRepositoryImpl(
    private val api: ConnectionsApi,
    private val dao: PatientDao,
    private val selection: PatientSelection,
    private val sessionRepository: SessionRepository,
) : PatientRepository {

    override val patients: Flow<List<Patient>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    override val selectedId: Flow<String?> = dao.observeSelectedId()

    override val selected: Flow<Patient?> =
        combine(patients, selectedId) { list, id -> list.firstOrNull { it.id == id } }

    override suspend fun refresh(): Boolean {
        if (sessionRepository.state.value !is SessionState.SignedIn) return false
        return try {
            val response = api.connections()
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status != 0) return false
            selection.update(response.data.orEmpty())
            true
        } catch (e: HttpException) {
            Log.w(TAG, "Patients request failed", e)
            false
        } catch (e: SerializationException) {
            logUnexpectedResponse(TAG, "Unexpected connections response", e)
            false
        } catch (e: IOException) {
            Log.w(TAG, "Patients request failed", e)
            false
        }
    }

    override suspend fun select(id: String): Boolean = selection.select(id)

    private companion object {
        const val TAG = "PatientRepository"
    }
}
