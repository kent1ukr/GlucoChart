package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.local.LogbookSeen
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.toLogbookEntry
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.domain.alert.alertType
import com.kent1ukr.glucochart.core.domain.alert.checkLogbook
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.SessionState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class LogbookRepositoryImpl(
    private val api: ConnectionsApi,
    private val patientRepository: PatientRepository,
    private val sessionRepository: SessionRepository,
    private val patientDao: PatientDao,
    private val alertSink: GlucoseAlertSink,
) : LogbookRepository {

    // The refresh loop and the one-off fallback fetch may check at the same time; an entry must
    // be announced only once.
    private val checkMutex = Mutex()

    override suspend fun load(): LogbookResult = fetch().result

    override suspend fun checkForNewEntries(): List<LogbookEntry> = checkMutex.withLock {
        val fetched = fetch()
        val entries = (fetched.result as? LogbookResult.Loaded)?.entries ?: return emptyList()
        val patientId = fetched.patientId ?: return emptyList()
        val seen = patientDao.logbookSeen()?.let(LogbookSeen::decode)
        val check = checkLogbook(entries, seen, System.currentTimeMillis())
        // Written only while this patient is still selected, so a switch during the request
        // doesn't announce the previous patient's entries.
        if (patientDao.updateLogbookSeen(patientId, LogbookSeen.encode(check.seen)) == 0) return emptyList()
        check.alerts.forEach { alertSink.alert(it.kind.alertType(), it.reading) }
        check.alerts
    }

    private class Fetched(val patientId: String?, val result: LogbookResult)

    private suspend fun fetch(): Fetched {
        if (sessionRepository.state.first { it != SessionState.Unknown } !is SessionState.SignedIn) {
            return Fetched(null, LogbookResult.NotSignedIn)
        }
        var patientId: String? = null
        val result = try {
            // Nothing is selected before the first patient list has been fetched.
            patientId = patientRepository.selectedId.first()
                ?: patientRepository.refresh().let { patientRepository.selectedId.first() }
                ?: return Fetched(null, LogbookResult.NoPatient)
            val response = api.logbook(patientId)
            response.ticket?.token?.let { sessionRepository.updateToken(it, response.ticket.expires) }
            if (response.status != 0) {
                LogbookResult.Failed(response.status)
            } else {
                val id = patientId
                LogbookResult.Loaded(
                    response.data.orEmpty()
                        .mapNotNull { it.toLogbookEntry(id) }
                        .sortedByDescending { it.reading.timestampMillis },
                )
            }
        } catch (e: HttpException) {
            if (e.code() == 401) LogbookResult.Unauthorized else LogbookResult.Failed(e.code())
        } catch (e: SerializationException) {
            logUnexpectedResponse(TAG, "Unexpected logbook response", e)
            LogbookResult.Failed(null)
        } catch (e: IOException) {
            Log.w(TAG, "Logbook request failed", e)
            LogbookResult.NetworkError
        }
        return Fetched(patientId, result)
    }

    private companion object {
        const val TAG = "LogbookRepository"
    }
}
