package com.kent1ukr.glucochart.core.domain.alert

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading

/** Why no new glucose data arrives; picks the alert's text. */
enum class SignalLossCause {
    /** The watch's own requests fail: it has no connection. */
    WATCH_OFFLINE,

    /** Requests succeed but the data is old: sensor, phone or upload problem. */
    NO_NEW_DATA,
}

sealed interface SignalCheck {
    data object Unchanged : SignalCheck

    /** The newest reading just turned stale: alert once for this gap. */
    data object Lost : SignalCheck

    /** Fresh data is back after an alert: remove it. */
    data object Restored : SignalCheck
}

/**
 * Signal loss starts when the newest reading turns stale, i.e. when the UI starts showing "--".
 * [alertedFor] is the patient already alerted for in the current gap (null if none), so each gap
 * alerts once; another patient's stale reading is a new gap. No reading at all is not a gap.
 */
fun checkSignalLoss(latest: GlucoseReading?, nowMillis: Long, alertedFor: String?): SignalCheck = when {
    latest == null -> SignalCheck.Unchanged
    latest.isStale(nowMillis) ->
        if (alertedFor == latest.patientId) SignalCheck.Unchanged else SignalCheck.Lost
    alertedFor != null -> SignalCheck.Restored
    else -> SignalCheck.Unchanged
}

/** When [latest] turns stale, in wall-clock time; [checkSignalLoss] reports [SignalCheck.Lost] from then on. */
fun signalLossAtMillis(latest: GlucoseReading): Long =
    latest.timestampMillis + GlucoseReading.STALE_AFTER_MILLIS + 1
