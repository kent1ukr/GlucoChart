package com.kent1ukr.glucochart.core.domain.model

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
 * The [readings] (oldest first) a chart draws: one per 15 minutes plus the newest, so a chart of
 * stored readings looks like the app's chart, which draws LibreLinkUp's 15-minute history and the
 * latest value.
 *
 * The readings are split into 15-minute slots and each slot keeps one: a history point if it has
 * one, otherwise the reading closest to the slot's middle. The slots are lined up with the newest
 * history point, so history points stay in the middle of their slots; without history they follow
 * the clock. Either way they don't move when the chart's time window does, so the same points
 * are drawn on every update.
 */
fun chartReadings(readings: List<GlucoseReading>): List<GlucoseReading> {
    if (readings.size <= 2) return readings
    val anchor = readings.lastOrNull { it.isHistoryPoint }?.timestampMillis ?: 0L
    val kept = sortedMapOf<Long, GlucoseReading>()
    for (reading in readings) {
        val slot = Math.floorDiv(reading.timestampMillis - anchor + CHART_STEP_MILLIS / 2, CHART_STEP_MILLIS)
        val middle = anchor + slot * CHART_STEP_MILLIS
        val current = kept[slot]
        if (current == null || reading.drawnBefore(current, middle)) kept[slot] = reading
    }
    val newest = readings.last()
    return kept.values.toList().let { if (it.last() == newest) it else it + newest }
}

/**
 * LibreLinkUp's chart history (`graphData`) comes without a trend arrow; the readings stored every
 * minute have one.
 */
val GlucoseReading.isHistoryPoint: Boolean get() = trend == Trend.UNKNOWN

private fun GlucoseReading.drawnBefore(other: GlucoseReading, middle: Long): Boolean =
    if (isHistoryPoint != other.isHistoryPoint) {
        isHistoryPoint
    } else {
        abs(timestampMillis - middle) < abs(other.timestampMillis - middle)
    }

val CHART_STEP_MILLIS: Long = TimeUnit.MINUTES.toMillis(15)
