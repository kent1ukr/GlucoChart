package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.entity.toDomain
import com.kent1ukr.glucochart.core.data.local.entity.toEntity
import com.kent1ukr.glucochart.core.data.remote.LluServer
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.toReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.chartReadings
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
    private val selection: PatientSelection,
) : GlucoseRepository {

    // Complication requests and the app can ask at the same time; one request is enough.
    private val mutex = Mutex()

    override val latest: Flow<GlucoseReading?> = dao.observeLatest().map { it?.toDomain() }

    override suspend fun latestOnce(): GlucoseReading? = dao.latest()?.toDomain()

    override suspend fun refresh(): RefreshResult = mutex.withLock {
        if (!awaitSignedIn()) return RefreshResult.NotSignedIn
        try {
            val response = api.connections()
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status == LluServer.STATUS_APP_VERSION_TOO_OLD) {
                // Polling can't work again until the app is updated; say so instead of backing off.
                Log.w(TAG, "LibreLinkUp rejects the app version; signing out")
                sessionRepository.clear(SignOutReason.APP_VERSION_TOO_OLD)
                return RefreshResult.NotSignedIn
            }
            if (response.status != 0) return RefreshResult.Failed(response.status)

            val connections = response.data.orEmpty()
            val patientId = selection.update(connections) ?: return RefreshResult.NoData
            val reading = connections.firstOrNull { it.patientId == patientId }
                ?.glucoseMeasurement?.toReading(patientId)
                ?: return RefreshResult.NoData

            when (store(reading)) {
                Stored.YES -> RefreshResult.Updated(reading)
                Stored.SIGNED_OUT -> RefreshResult.NotSignedIn
                Stored.OTHER_PATIENT -> RefreshResult.NoData
            }
        } catch (e: HttpException) {
            if (e.code() == 401) RefreshResult.Unauthorized else RefreshResult.Failed(e.code(), e.retryAfterMillis())
        } catch (e: SerializationException) {
            logUnexpectedResponse(TAG, "Unexpected connections response", e)
            RefreshResult.Failed(null)
        } catch (e: IOException) {
            Log.w(TAG, "Connections request failed", e)
            RefreshResult.NetworkError
        }
    }

    override suspend fun loadGraph(): GraphResult {
        if (!awaitSignedIn()) return GraphResult.NotSignedIn
        return try {
            val patientId = selection.selectedId()
                ?: api.connections().let { response ->
                    response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
                    if (response.status == 0) selection.update(response.data.orEmpty()) else null
                }
                ?: return GraphResult.NoData
            val response = api.graph(patientId)
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status != 0) return GraphResult.Failed(response.status)

            val history = response.data?.graphData.orEmpty()
                .mapNotNull { it.toReading(patientId) }
                .sortedBy { it.timestampMillis }
            val latest = response.data?.connection?.glucoseMeasurement?.toReading(patientId)
            // Stored too, so the tile can draw the chart without the network.
            when (mutex.withLock { store(history + listOfNotNull(latest)) }) {
                Stored.SIGNED_OUT -> return GraphResult.NotSignedIn
                // Another patient was chosen meanwhile; the caller loads again for them.
                Stored.OTHER_PATIENT -> return GraphResult.NoData
                Stored.YES -> Unit
            }

            // graphData stops up to 15 minutes before the latest measurement; ending the line on it
            // keeps the chart's last point equal to the value shown above it.
            val points = if (latest != null && latest.timestampMillis > (history.lastOrNull()?.timestampMillis ?: Long.MIN_VALUE)) {
                history + latest
            } else {
                history
            }
            val connection = response.data?.connection
            if (points.isEmpty()) {
                GraphResult.NoData
            } else {
                GraphResult.Loaded(GlucoseGraph(points, connection?.targetLow, connection?.targetHigh))
            }
        } catch (e: HttpException) {
            if (e.code() == 401) GraphResult.Unauthorized else GraphResult.Failed(e.code())
        } catch (e: SerializationException) {
            logUnexpectedResponse(TAG, "Unexpected graph response", e)
            GraphResult.Failed(null)
        } catch (e: IOException) {
            Log.w(TAG, "Graph request failed", e)
            GraphResult.NetworkError
        }
    }

    // At app start the stored session may still be loading.
    private suspend fun awaitSignedIn(): Boolean =
        sessionRepository.state.first { it != SessionState.Unknown } is SessionState.SignedIn

    private enum class Stored { YES, SIGNED_OUT, OTHER_PATIENT }

    override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? {
        val patient = selection.selectedPatient() ?: return null
        val points = chartReadings(dao.readingsSince(patient.id, sinceMillis).map { it.toDomain() })
        if (points.isEmpty()) return null
        return GlucoseGraph(points, patient.targetLowMgDl, patient.targetHighMgDl)
    }

    /** Must be called under [mutex]. */
    private suspend fun store(reading: GlucoseReading): Stored = store(listOf(reading))

    /** Must be called under [mutex]. All [readings] belong to one patient. */
    private suspend fun store(readings: List<GlucoseReading>): Stored {
        // A sign-out or a patient switch while the request was running must not leave data behind.
        if (sessionRepository.state.value !is SessionState.SignedIn) return Stored.SIGNED_OUT
        val patientId = readings.firstOrNull()?.patientId ?: return Stored.YES
        if (patientId != selection.selectedId()) return Stored.OTHER_PATIENT
        dao.upsertAll(readings.map { it.toEntity() })
        dao.deleteOlderThan(System.currentTimeMillis() - HISTORY_MILLIS)
        return Stored.YES
    }

    /** Only the delay-seconds form; an HTTP date is ignored and the caller's own backoff applies. */
    private fun HttpException.retryAfterMillis(): Long? =
        response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull()
            ?.takeIf { it >= 0 }
            ?.let { TimeUnit.SECONDS.toMillis(it) }

    private companion object {
        const val TAG = "GlucoseRepository"
        val HISTORY_MILLIS = TimeUnit.HOURS.toMillis(24)
    }
}
