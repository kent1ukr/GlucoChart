package com.kent1ukr.cgm.core.data.repository

import android.util.Log
import com.kent1ukr.cgm.core.data.remote.api.ConnectionsApi
import com.kent1ukr.cgm.core.data.remote.dto.response.toLogbookEntry
import com.kent1ukr.cgm.core.domain.model.SessionState
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class LogbookRepositoryImpl(
    private val api: ConnectionsApi,
    private val patientRepository: PatientRepository,
    private val sessionRepository: SessionRepository,
) : LogbookRepository {

    override suspend fun load(): LogbookResult {
        if (sessionRepository.state.first { it != SessionState.Unknown } !is SessionState.SignedIn) {
            return LogbookResult.NotSignedIn
        }
        return try {
            // Nothing is selected before the first patient list has been fetched.
            val patientId = patientRepository.selectedId.first()
                ?: patientRepository.refresh().let { patientRepository.selectedId.first() }
                ?: return LogbookResult.NoPatient
            val response = api.logbook(patientId)
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status != 0) return LogbookResult.Failed(response.status)
            val entries = response.data.orEmpty()
                .mapNotNull { it.toLogbookEntry(patientId) }
                .sortedByDescending { it.reading.timestampMillis }
            LogbookResult.Loaded(entries)
        } catch (e: HttpException) {
            if (e.code() == 401) LogbookResult.Unauthorized else LogbookResult.Failed(e.code())
        } catch (e: SerializationException) {
            Log.w(TAG, "Unexpected logbook response", e)
            LogbookResult.Failed(null)
        } catch (e: IOException) {
            Log.w(TAG, "Logbook request failed", e)
            LogbookResult.NetworkError
        }
    }

    private companion object {
        const val TAG = "LogbookRepository"
    }
}
