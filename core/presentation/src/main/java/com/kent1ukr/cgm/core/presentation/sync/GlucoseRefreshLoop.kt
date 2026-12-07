package com.kent1ukr.cgm.core.presentation.sync

import android.os.SystemClock
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.GraphResult
import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.data.repository.RefreshResult
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgm.core.presentation.session.RenewResult
import com.kent1ukr.cgm.core.presentation.session.SessionRenewer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

data class GlucoseRefreshConfig(
    /** LibreLinkUp gets a new measurement every minute. */
    val intervalMillis: Long,
    /**
     * After the first response with a reading, the next request is sent this long after that
     * reading's measurement time, so later requests land just after each new measurement.
     */
    val alignAfterMeasurementMillis: Long,
)

fun provideGlucoseRefreshConfig() = GlucoseRefreshConfig(
    intervalMillis = TimeUnit.SECONDS.toMillis(60),
    alignAfterMeasurementMillis = TimeUnit.SECONDS.toMillis(65),
)

interface Clock {
    /** Monotonic time that keeps counting while the device sleeps (unlike coroutine delays). */
    fun elapsedMillis(): Long

    /** Wall-clock time, comparable with measurement timestamps. */
    fun currentTimeMillis(): Long
}

class AndroidClock : Clock {
    override fun elapsedMillis(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}

typealias WakeLockRunner = suspend (block: suspend () -> RefreshResult) -> RefreshResult

class GlucoseRefreshLoop(
    private val glucoseRepository: GlucoseRepository,
    private val logbookRepository: LogbookRepository,
    private val updater: GlucoseSurfaceUpdater,
    private val config: GlucoseRefreshConfig,
    private val clock: Clock,
    private val renewer: SessionRenewer,
) {
    private val wakeUps = Channel<Unit>(Channel.CONFLATED)

    /**
     * Re-checks the schedule, e.g. when the screen turns on. Coroutine timers don't run while the
     * watch is asleep, so a request that became due during sleep is only sent after a wake-up.
     * A wake-up never sends a request before it's due.
     */
    fun wakeUp() {
        wakeUps.trySend(Unit)
    }

    suspend fun run(wakeLock: WakeLockRunner = { it() }) {
        var nextDue = clock.elapsedMillis()
        var aligned = false
        // The patient whose chart history is stored; fetched again after a patient switch.
        var historyFor: String? = null
        while (currentCoroutineContext().isActive) {
            waitUntil(nextDue)
            val result = wakeLock {
                refreshRenewingSession().also { result ->
                    val patientId = (result as? RefreshResult.Updated)?.reading?.patientId
                    if (patientId != null && patientId != historyFor &&
                        glucoseRepository.loadGraph() is GraphResult.Loaded
                    ) {
                        historyFor = patientId
                    }
                    updater.requestUpdateAll()
                    // Alarms come from new logbook entries; checked in the same wake-up.
                    if (result != RefreshResult.NotSignedIn) logbookRepository.checkForNewEntries()
                }
            }
            if (result == RefreshResult.NotSignedIn) return

            val now = clock.elapsedMillis()
            nextDue = if (!aligned && result is RefreshResult.Updated) {
                aligned = true
                now + delayUntilAligned(result.reading)
            } else {
                nextOnSchedule(previousDue = nextDue, now = now)
            }
        }
    }

    /** A rejected token is renewed once and the request repeated, so the user sees no gap. */
    private suspend fun refreshRenewingSession(): RefreshResult {
        val result = glucoseRepository.refresh()
        if (result != RefreshResult.Unauthorized) return result
        return when (renewer.renew()) {
            RenewResult.Renewed -> glucoseRepository.refresh()
            is RenewResult.SignedOut -> RefreshResult.NotSignedIn
            RenewResult.NotNow -> result
        }
    }

    private fun delayUntilAligned(reading: GlucoseReading): Long {
        var delay = reading.timestampMillis + config.alignAfterMeasurementMillis - clock.currentTimeMillis()
        while (delay <= 0) delay += config.intervalMillis
        // A watch clock that is behind the server would push the target out; never wait longer
        // than a fresh measurement needs.
        return delay.coerceAtMost(config.alignAfterMeasurementMillis)
    }

    private fun nextOnSchedule(previousDue: Long, now: Long): Long {
        var next = previousDue + config.intervalMillis
        while (next <= now) next += config.intervalMillis
        return next
    }

    private suspend fun waitUntil(dueElapsedMillis: Long) {
        while (true) {
            val remaining = dueElapsedMillis - clock.elapsedMillis()
            if (remaining <= 0) return
            // Returns on timeout or wake-up; either way, re-check against the sleep-aware clock.
            withTimeoutOrNull(remaining) { wakeUps.receive() }
        }
    }
}
