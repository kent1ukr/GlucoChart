package com.kent1ukr.cgmprovider.domain.alert

import com.kent1ukr.cgmprovider.domain.model.GlucoseReading

enum class GlucoseAlertType { HIGH, LOW }

data class AlertChanges(
    val raise: Set<GlucoseAlertType>,
    val clear: Set<GlucoseAlertType>,
)

/**
 * An alarm is raised only when a flag changes from false to true between two consecutive
 * measurements; staying high or low doesn't alarm again. Without a previous measurement there is no
 * change to detect. A re-fetched or older measurement changes nothing.
 */
fun alertChanges(previous: GlucoseReading?, current: GlucoseReading): AlertChanges {
    if (previous != null && current.timestampMillis <= previous.timestampMillis) {
        return AlertChanges(emptySet(), emptySet())
    }
    val raise = buildSet {
        if (previous != null && !previous.isHigh && current.isHigh) add(GlucoseAlertType.HIGH)
        if (previous != null && !previous.isLow && current.isLow) add(GlucoseAlertType.LOW)
    }
    // A shown alarm must not outlive the condition it warns about.
    val clear = buildSet {
        if (!current.isHigh) add(GlucoseAlertType.HIGH)
        if (!current.isLow) add(GlucoseAlertType.LOW)
    }
    return AlertChanges(raise, clear)
}

interface GlucoseAlertSink {
    fun raise(type: GlucoseAlertType, reading: GlucoseReading)
    fun clear(type: GlucoseAlertType)
}
