package com.kent1ukr.glucochart.core.domain.alert

import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import java.util.concurrent.TimeUnit

enum class GlucoseAlertType { NORMAL, HIGH, LOW }

/** Unknown logbook entries are announced like a reading rather than dropped. */
fun LogbookEntryKind.alertType(): GlucoseAlertType = when (this) {
    LogbookEntryKind.LOW_ALARM -> GlucoseAlertType.LOW
    LogbookEntryKind.HIGH_ALARM -> GlucoseAlertType.HIGH
    LogbookEntryKind.READING, LogbookEntryKind.OTHER -> GlucoseAlertType.NORMAL
}

data class LogbookCheck(
    /** Oldest first. */
    val alerts: List<LogbookEntry>,
    val seenUntilMillis: Long,
)

/** Entries older than this are recorded without an alarm, e.g. after the app was closed for hours. */
val MAX_ALERT_AGE_MILLIS: Long = TimeUnit.MINUTES.toMillis(15)

/**
 * Every logbook entry newer than [seenUntilMillis] is announced once. Without a [seenUntilMillis]
 * (first check after sign-in or a patient switch) the current entries only become the baseline, so
 * two weeks of history don't all alarm at once.
 */
fun checkLogbook(entries: List<LogbookEntry>, seenUntilMillis: Long?, nowMillis: Long): LogbookCheck {
    val newest = entries.maxOfOrNull { it.reading.timestampMillis }
    // An empty logbook still counts as seen, so its first entry later on is announced.
    if (seenUntilMillis == null) return LogbookCheck(emptyList(), newest ?: 0L)
    val alerts = entries
        .filter { it.reading.timestampMillis > seenUntilMillis }
        .filter { nowMillis - it.reading.timestampMillis <= MAX_ALERT_AGE_MILLIS }
        .sortedBy { it.reading.timestampMillis }
    return LogbookCheck(alerts, maxOf(seenUntilMillis, newest ?: seenUntilMillis))
}

interface GlucoseAlertSink {
    fun alert(type: GlucoseAlertType, reading: GlucoseReading)

    /** No new glucose data for [GlucoseReading.STALE_AFTER_MILLIS]; sounds like a low or high alert. */
    fun signalLost(cause: SignalLossCause)

    /** Fresh data arrived after [signalLost]: its alert is removed. */
    fun signalRestored()

    /** On patient switch and sign-out: what's on screen belongs to the previous person. */
    fun clearAll()

    /**
     * The app signed the user out by itself ([reason]): updates and alarms have stopped until the
     * user signs in again. Not removed by [clearAll].
     */
    fun signedOut(reason: SignOutReason)

    /** Signed in again: the [signedOut] notice goes away. */
    fun clearSignedOut()
}
