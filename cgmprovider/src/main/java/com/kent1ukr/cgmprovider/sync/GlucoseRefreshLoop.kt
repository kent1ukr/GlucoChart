package com.kent1ukr.cgmprovider.sync

import android.os.SystemClock
import com.kent1ukr.cgmprovider.data.repository.GlucoseRepository
import com.kent1ukr.cgmprovider.data.repository.RefreshResult
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.ui.complication.ComplicationUpdater
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

data class GlucoseRefreshConfig(
    /** Time between requests once aligned. LibreLinkUp gets a new measurement every minute. */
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

/** Keeps the CPU awake for the duration of the block; a no-op outside Android. */
typealias WakeLockRunner = suspend (block: suspend () -> RefreshResult) -> RefreshResult

/**
 * Fetches the latest reading and pushes it to the watch face:
 * 1. right away;
 * 2. after the first response with a reading: at measurement time + [GlucoseRefreshConfig.alignAfterMeasurementMillis];
 * 3. then every [GlucoseRefreshConfig.intervalMillis].
 *
 * Returns when nobody is signed in any more.
 */
class GlucoseRefreshLoop(
    private val glucoseRepository: GlucoseRepository,
    private val updater: ComplicationUpdater,
    private val config: GlucoseRefreshConfig,
    private val clock: Clock,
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
        while (currentCoroutineContext().isActive) {
            waitUntil(nextDue)
            val result = wakeLock {
                glucoseRepository.refresh().also { updater.requestUpdateAll() }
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

    /** Time until measurement + 65 s; if that has passed, the next 60 s step after it. */
    private fun delayUntilAligned(reading: GlucoseReading): Long {
        var delay = reading.timestampMillis + config.alignAfterMeasurementMillis - clock.currentTimeMillis()
        while (delay <= 0) delay += config.intervalMillis
        // A watch clock that is behind the server would push the target out; never wait longer
        // than a fresh measurement needs.
        return delay.coerceAtMost(config.alignAfterMeasurementMillis)
    }

    /** Keeps the 60 s grid; after a long sleep, skips the slots that were missed. */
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
