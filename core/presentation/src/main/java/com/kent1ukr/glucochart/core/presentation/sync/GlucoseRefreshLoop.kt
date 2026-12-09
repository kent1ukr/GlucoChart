package com.kent1ukr.glucochart.core.presentation.sync

import android.os.SystemClock
import android.util.Log
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.domain.alert.SignalCheck
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.domain.alert.checkSignalLoss
import com.kent1ukr.glucochart.core.domain.alert.signalLossAtMillis
import com.kent1ukr.glucochart.core.domain.model.CHART_STEP_MILLIS
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.core.presentation.session.RenewResult
import com.kent1ukr.glucochart.core.presentation.session.SessionRenewer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.catch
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
    /** Longest wait between failed rounds; the wait doubles from [intervalMillis] up to this. */
    val maxBackoffMillis: Long = TimeUnit.MINUTES.toMillis(10),
    /** A server's `Retry-After` is honoured up to this. */
    val maxRetryAfterMillis: Long = TimeUnit.MINUTES.toMillis(30),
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

/** Whether the refresh loop is running, i.e. the app fetches every minute on its own. */
interface RefreshLoopStatus {
    val isRunning: Boolean
}

typealias WakeLockRunner = suspend (block: suspend () -> RefreshResult) -> RefreshResult

class GlucoseRefreshLoop(
    private val glucoseRepository: GlucoseRepository,
    private val logbookRepository: LogbookRepository,
    private val updater: GlucoseSurfaceUpdater,
    private val alertSink: GlucoseAlertSink,
    private val config: GlucoseRefreshConfig,
    private val clock: Clock,
    private val wakeUpAlarm: WakeUpAlarm,
    private val renewer: SessionRenewer,
) : RefreshLoopStatus {
    @Volatile override var isRunning = false
        private set

    private val wakeUps = Channel<Unit>(Channel.CONFLATED)

    // Set while waiting after a round that failed for lack of a connection.
    @Volatile private var waitingForNetwork = false
    @Volatile private var retryNow = false

    // The patient already alerted for in the current signal gap; also read by the watcher in run().
    @Volatile private var signalLostFor: String? = null

    // Only touched by the rounds: whether the last one failed for lack of a connection (picks the
    // alert's text).
    private var lastRoundOffline = false

    // Set when a reading was stored while a signal-loss alert is up: check it without a request.
    @Volatile private var recheckSignal = false

    // Only touched by the rounds, for the chart history: the patient whose stored history has no
    // gap, the last reading a round got, and when a failed history load may be tried again.
    private var historyFor: String? = null
    private var lastReading: GlucoseReading? = null
    private var historyRetryAt: Long? = null

    /**
     * Re-checks the schedule: called by the [WakeUpAlarm] and when the screen turns on. Coroutine
     * timers don't run while the device sleeps, so a due request waits for a wake-up. A wake-up
     * never sends a request before it's due.
     */
    fun wakeUp() {
        wakeUps.trySend(Unit)
    }

    /**
     * The device got a network connection. When the last round failed for lack of one, the next
     * request goes out now instead of after the backoff; otherwise nothing changes.
     */
    fun networkAvailable() {
        if (!waitingForNetwork) return
        retryNow = true
        wakeUps.trySend(Unit)
    }

    suspend fun run(wakeLock: WakeLockRunner = { it() }) = coroutineScope {
        isRunning = true
        // Another path (the complication's own fetch, the app) can store a fresh reading while the
        // rounds back off; the signal-loss alert must go then, not at the next round.
        val watcher = launch {
            glucoseRepository.latest.catch { Log.e(TAG, "Stopped watching stored readings", it) }.collect {
                if (signalLostFor != null) {
                    recheckSignal = true
                    wakeUps.trySend(Unit)
                }
            }
        }
        try {
            runRounds(wakeLock)
        } finally {
            isRunning = false
            watcher.cancel()
            wakeUpAlarm.cancel()
        }
    }

    private suspend fun runRounds(wakeLock: WakeLockRunner) {
        var nextDue = clock.elapsedMillis()
        var aligned = false
        var failures = 0
        // When the newest reading turns stale (elapsed time); checked even between requests, so a
        // long backoff doesn't delay the signal-loss alert.
        var signalCheckDue: Long? = null
        signalLostFor = null
        lastRoundOffline = false
        historyFor = null
        lastReading = null
        historyRetryAt = null
        while (currentCoroutineContext().isActive) {
            waitUntil(minOf(nextDue, signalCheckDue ?: Long.MAX_VALUE))
            if (!retryNow && clock.elapsedMillis() < nextDue) {
                // The stale threshold was reached, or another path stored a reading: no request.
                val lostBefore = signalLostFor
                signalCheckDue = checkSignalSafely()
                // Widgets don't redraw on their own: the value's age must show with the alert.
                if (signalLostFor != lostBefore) safely("Surface update") { updater.requestUpdateAll() }
                continue
            }
            waitingForNetwork = false
            retryNow = false
            val result = safeRound {
                wakeLock {
                    refreshRenewingSession().also { result ->
                        updateHistory(result)
                        updater.requestUpdateAll()
                        // Alarms come from new logbook entries; checked in the same wake-up. Skipped
                        // after a failure: it would fail for the same reason.
                        if (result != RefreshResult.NotSignedIn && !result.isFailure()) {
                            logbookRepository.checkForNewEntries()
                        }
                    }
                }
            }
            if (result == RefreshResult.NotSignedIn) return
            lastRoundOffline = result == RefreshResult.NetworkError

            val now = clock.elapsedMillis()
            if (result.isFailure()) {
                failures++
                // The wait shifts the schedule; the next reading aligns it again.
                aligned = false
                nextDue = now + delayAfterFailure(failures, result)
                waitingForNetwork = lastRoundOffline
            } else {
                failures = 0
                nextDue = if (!aligned && result is RefreshResult.Updated) {
                    aligned = true
                    now + delayUntilAligned(result.reading)
                } else {
                    nextOnSchedule(previousDue = nextDue, now = now)
                }
            }
            signalCheckDue = checkSignalSafely()
        }
    }

    /**
     * Keeps the stored chart history whole: it's loaded for each patient, and again after a gap in
     * the readings (offline, or no data from the sensor), since LibreLinkUp has the history the
     * per-minute requests missed. A failed load is tried again after [HISTORY_RETRY_MILLIS], not
     * every round.
     */
    private suspend fun updateHistory(result: RefreshResult) {
        val reading = (result as? RefreshResult.Updated)?.reading
        if (reading == null) {
            // No reading for the selected patient: its stored readings may be gone (nobody shares
            // any more), so the next reading loads the history again. A failure doesn't clear them.
            if (result == RefreshResult.NoData) historyFor = null
            return
        }
        val previous = lastReading
        lastReading = reading
        if (previous == null || previous.patientId != reading.patientId) {
            // A switch deletes the readings, so switching back needs the history again too.
            historyFor = null
            historyRetryAt = null
        } else if (reading.timestampMillis - previous.timestampMillis > CHART_STEP_MILLIS) {
            historyFor = null
        }
        if (historyFor == reading.patientId) return
        val retryAt = historyRetryAt
        if (retryAt != null && clock.elapsedMillis() < retryAt) return
        if (glucoseRepository.loadGraph() is GraphResult.Loaded) {
            historyFor = reading.patientId
            historyRetryAt = null
        } else {
            historyRetryAt = clock.elapsedMillis() + HISTORY_RETRY_MILLIS
        }
    }

    /**
     * An error nothing else catches (the database, the network stack) must not end the loop: it
     * would crash the app and stop the alarms. The round counts as failed and is backed off.
     */
    private suspend fun safeRound(round: suspend () -> RefreshResult): RefreshResult =
        safely("Update round", fallback = { RefreshResult.Failed(status = null) }) { round() }

    /** If the check fails it's tried again a minute later. */
    private suspend fun checkSignalSafely(): Long? =
        safely("Signal check", fallback = { clock.elapsedMillis() + config.intervalMillis }) { checkSignal() }

    private suspend fun safely(what: String, block: suspend () -> Unit) = safely(what, fallback = {}, block)

    private suspend fun <T> safely(what: String, fallback: () -> T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "$what failed", e)
        fallback()
    }

    /**
     * Alerts once when the newest reading turns stale and removes the alert when fresh data is
     * back. Returns when to check again without a request (elapsed time), or null if not needed.
     */
    private suspend fun checkSignal(): Long? {
        recheckSignal = false
        val latest = glucoseRepository.latestOnce() ?: return null
        val nowWall = clock.currentTimeMillis()
        when (checkSignalLoss(latest, nowWall, signalLostFor)) {
            SignalCheck.Lost -> {
                signalLostFor = latest.patientId
                alertSink.signalLost(
                    if (lastRoundOffline) SignalLossCause.WATCH_OFFLINE else SignalLossCause.NO_NEW_DATA
                )
            }
            SignalCheck.Restored -> {
                signalLostFor = null
                alertSink.signalRestored()
            }
            SignalCheck.Unchanged -> Unit
        }
        if (signalLostFor == latest.patientId) return null // already alerted for this gap
        return clock.elapsedMillis() + (signalLossAtMillis(latest) - nowWall).coerceAtLeast(0)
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

    /** An unofficial API: an outage must not turn into a request every minute. */
    private fun delayAfterFailure(failures: Int, result: RefreshResult): Long {
        var backoff = config.intervalMillis
        repeat(failures - 1) {
            if (backoff >= config.maxBackoffMillis) return@repeat
            backoff *= 2
        }
        backoff = backoff.coerceAtMost(config.maxBackoffMillis)
        val retryAfter = (result as? RefreshResult.Failed)?.retryAfterMillis
            ?.coerceAtMost(config.maxRetryAfterMillis)
            ?: 0
        return maxOf(backoff, retryAfter)
    }

    /** A 401 is only here when renewal couldn't help yet, so it counts as a failure too. */
    private fun RefreshResult.isFailure() =
        this == RefreshResult.NetworkError || this == RefreshResult.Unauthorized || this is RefreshResult.Failed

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
        // The timeout below doesn't run while the device sleeps; the alarm wakes it and calls
        // wakeUp(), which ends the wait so the elapsed-time check below sees the step is due.
        wakeUpAlarm.setAt(dueElapsedMillis)
        while (true) {
            val remaining = dueElapsedMillis - clock.elapsedMillis()
            if (remaining <= 0 || retryNow || recheckSignal) return
            // Returns on timeout or wake-up; either way, re-check against the sleep-aware clock.
            withTimeoutOrNull(remaining) { wakeUps.receive() }
        }
    }

    private companion object {
        const val TAG = "GlucoseRefreshLoop"
        val HISTORY_RETRY_MILLIS = TimeUnit.MINUTES.toMillis(15)
    }
}
