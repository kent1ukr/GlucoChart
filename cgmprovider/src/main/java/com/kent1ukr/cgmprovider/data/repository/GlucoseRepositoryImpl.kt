package com.kent1ukr.cgmprovider.data.repository

import android.util.Log
import com.kent1ukr.cgmprovider.data.local.dao.GlucoseDao
import com.kent1ukr.cgmprovider.data.local.entity.toDomain
import com.kent1ukr.cgmprovider.data.local.entity.toEntity
import com.kent1ukr.cgmprovider.data.remote.api.ConnectionsApi
import com.kent1ukr.cgmprovider.data.remote.dto.response.toReading
import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgmprovider.domain.alert.alertChanges
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.domain.model.SessionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit

class GlucoseRepositoryImpl(
    private val api: ConnectionsApi,
    private val dao: GlucoseDao,
    private val sessionRepository: SessionRepository,
    private val alertSink: GlucoseAlertSink,
) : GlucoseRepository {

    // Complication requests and the app can ask at the same time; one request is enough.
    private val mutex = Mutex()

    override val latest: Flow<GlucoseReading?> = dao.observeLatest().map { it?.toDomain() }

    override suspend fun latestOnce(): GlucoseReading? = dao.latest()?.toDomain()

    override suspend fun refresh(): RefreshResult = mutex.withLock {
        // At app start the stored session may still be loading.
        if (sessionRepository.state.first { it != SessionState.Unknown } !is SessionState.SignedIn) {
            return RefreshResult.NotSignedIn
        }
        try {
            val response = api.connections()
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status != 0) return RefreshResult.Failed(response.status)

            // LibreLinkUp is a follower app; the first person sharing data with this account is shown.
            val reading = response.data.orEmpty().firstNotNullOfOrNull { connection ->
                val patientId = connection.patientId ?: return@firstNotNullOfOrNull null
                connection.glucoseMeasurement?.toReading(patientId)
            } ?: return RefreshResult.NoData

            // A logout while the request was running must not leave data behind.
            if (sessionRepository.state.value !is SessionState.SignedIn) return RefreshResult.NotSignedIn
            val previous = dao.latest()?.toDomain()
            dao.upsert(reading.toEntity())
            dao.deleteOlderThan(System.currentTimeMillis() - HISTORY_MILLIS)
            notifyAlerts(previous, reading)
            RefreshResult.Updated(reading)
        } catch (e: HttpException) {
            if (e.code() == 401) RefreshResult.Unauthorized else RefreshResult.Failed(e.code())
        } catch (e: SerializationException) {
            Log.w(TAG, "Unexpected connections response", e)
            RefreshResult.Failed(null)
        } catch (e: IOException) {
            Log.w(TAG, "Connections request failed", e)
            RefreshResult.NetworkError
        }
    }

    private fun notifyAlerts(previous: GlucoseReading?, current: GlucoseReading) {
        val changes = alertChanges(previous, current)
        changes.clear.forEach(alertSink::clear)
        changes.raise.forEach { alertSink.raise(it, current) }
    }

    private companion object {
        const val TAG = "GlucoseRepository"
        val HISTORY_MILLIS = TimeUnit.HOURS.toMillis(24)
    }
}
