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

/**
 * Identifies a logbook entry: its time and kind. Two entries in the same second count as two, and
 * an entry uploaded late is new even if it's older than one already seen.
 */
data class LogbookEntryKey(val timestampMillis: Long, val kind: LogbookEntryKind)

val LogbookEntry.key: LogbookEntryKey get() = LogbookEntryKey(reading.timestampMillis, kind)

data class LogbookCheck(
    /** Oldest first. */
    val alerts: List<LogbookEntry>,
    /** The entries to remember as seen; only recent ones, since older ones can't alarm anyway. */
    val seen: Set<LogbookEntryKey>,
)

/** Entries older than this are recorded without an alarm, e.g. after the app was closed for hours. */
val MAX_ALERT_AGE_MILLIS: Long = TimeUnit.MINUTES.toMillis(15)

/**
 * How long a seen entry is remembered. Longer than [MAX_ALERT_AGE_MILLIS], so a phone clock that
 * runs a little fast doesn't forget an entry that could still alarm.
 */
val SEEN_RETENTION_MILLIS: Long = TimeUnit.HOURS.toMillis(1)

/**
 * Every logbook entry not in [seen] is announced once, if it's at most [MAX_ALERT_AGE_MILLIS] old.
 * Without [seen] (first check after sign-in or a patient switch) the current entries only become
 * the baseline, so two weeks of history don't all alarm at once.
 */
fun checkLogbook(entries: List<LogbookEntry>, seen: Set<LogbookEntryKey>?, nowMillis: Long): LogbookCheck {
    fun recent(key: LogbookEntryKey) = nowMillis - key.timestampMillis <= SEEN_RETENTION_MILLIS
    val current = entries.map { it.key }.filter(::recent).toSet()
    // An empty logbook still counts as a baseline, so its first entry later on is announced.
    if (seen == null) return LogbookCheck(emptyList(), current)
    val alerts = entries
        .filter { it.key !in seen }
        .filter { nowMillis - it.reading.timestampMillis <= MAX_ALERT_AGE_MILLIS }
        .distinctBy { it.key }
        .sortedBy { it.reading.timestampMillis }
    return LogbookCheck(alerts, seen.filter(::recent).toSet() + current)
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
