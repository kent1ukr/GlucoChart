package com.kent1ukr.cgm.core.domain.model

import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Oldest first. The last point is the latest known measurement, shown above the chart too. */
data class GlucoseGraph(
    val points: List<GlucoseReading>,
    val targetLowMgDl: Double? = null,
    val targetHighMgDl: Double? = null,
) {
    init {
        require(points.isNotEmpty())
    }

    val latest: GlucoseReading get() = points.last()
}

/**
 * The [readings] (oldest first) a chart draws: one every 15 minutes, like the LibreLinkUp chart
 * history, plus the newest. Readings stored every minute in between are skipped, so a chart of
 * stored readings looks like the app's chart, which draws the 15-minute history and the latest
 * value.
 *
 * After each kept reading, the next one is the reading closest to [CHART_STEP_MILLIS] later,
 * within [CHART_STEP_SLACK_MILLIS] either side; history points are 15 minutes apart, so they win
 * over the per-minute readings around them. After a gap, the first reading is kept.
 */
fun chartReadings(readings: List<GlucoseReading>): List<GlucoseReading> {
    if (readings.size <= 2) return readings
    val newest = readings.lastIndex
    val kept = mutableListOf(readings.first())
    var i = 1
    while (true) {
        val target = kept.last().timestampMillis + CHART_STEP_MILLIS
        while (i < newest && readings[i].timestampMillis < target - CHART_STEP_SLACK_MILLIS) i++
        if (i >= newest) break
        var best = i
        var j = i + 1
        while (j <= newest && readings[j].timestampMillis <= target + CHART_STEP_SLACK_MILLIS) {
            if (abs(readings[j].timestampMillis - target) < abs(readings[best].timestampMillis - target)) best = j
            j++
        }
        if (best == newest) break
        kept += readings[best]
        i = best + 1
    }
    kept += readings[newest]
    return kept
}

val CHART_STEP_MILLIS: Long = TimeUnit.MINUTES.toMillis(15)
val CHART_STEP_SLACK_MILLIS: Long = TimeUnit.MINUTES.toMillis(1)
