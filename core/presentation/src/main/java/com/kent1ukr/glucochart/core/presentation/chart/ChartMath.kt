package com.kent1ukr.glucochart.core.presentation.chart

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor

private const val MG_DL_PER_MMOL_L = 18.0

/** 1 mmol/L, or the same amount in mg/dL (18 mg/dL). */
private fun marginFor(unit: GlucoseUnit) = if (unit == GlucoseUnit.MMOL_L) 1.0 else MG_DL_PER_MMOL_L

data class ChartRange(
    val minValue: Double,
    val maxValue: Double,
    val startMillis: Long,
    val endMillis: Long,
)

fun chartRange(points: List<GlucoseReading>): ChartRange {
    require(points.isNotEmpty())
    val margin = marginFor(points.last().unit)
    return ChartRange(
        minValue = points.minOf { it.value } - margin,
        maxValue = points.maxOf { it.value } + margin,
        startMillis = points.first().timestampMillis,
        endMillis = points.last().timestampMillis,
    )
}

data class ChartPoint(val x: Float, val y: Float)

private fun ChartRange.xFor(millis: Long, width: Float): Float {
    val span = (endMillis - startMillis).toFloat()
    return if (span == 0f) width else (millis - startMillis) / span * width
}

private fun ChartRange.yFor(value: Double, height: Float): Float =
    height - ((value - minValue) / (maxValue - minValue)).toFloat() * height

/**
 * x by time rather than by index, so the shorter gap to the latest measurement isn't drawn as a
 * full 15-minute step. The newest point lands on the right edge.
 */
fun chartPoints(points: List<GlucoseReading>, width: Float, height: Float): List<ChartPoint> {
    val range = chartRange(points)
    return points.map { ChartPoint(range.xFor(it.timestampMillis, width), range.yFor(it.value, height)) }
}

enum class BandKind { BELOW_TARGET, IN_TARGET, ABOVE_TARGET }

data class ChartBand(val kind: BandKind, val top: Float, val bottom: Float)

/**
 * Bands are clipped to the chart's own range, so a target outside it hides that band instead of
 * stretching the chart.
 */
fun chartBands(
    points: List<GlucoseReading>,
    targetLowMgDl: Double?,
    targetHighMgDl: Double?,
    height: Float,
): List<ChartBand> {
    if (targetLowMgDl == null || targetHighMgDl == null || targetLowMgDl >= targetHighMgDl) return emptyList()
    val range = chartRange(points)
    val toUnit = { mgDl: Double -> if (points.last().unit == GlucoseUnit.MMOL_L) mgDl / MG_DL_PER_MMOL_L else mgDl }
    val lowY = range.yFor(toUnit(targetLowMgDl), height).coerceIn(0f, height)
    val highY = range.yFor(toUnit(targetHighMgDl), height).coerceIn(0f, height)
    return listOf(
        ChartBand(BandKind.BELOW_TARGET, top = lowY, bottom = height),
        ChartBand(BandKind.IN_TARGET, top = highY, bottom = lowY),
        ChartBand(BandKind.ABOVE_TARGET, top = 0f, bottom = highY),
    ).filter { it.bottom > it.top }
}

/** [major]: the local hour is a multiple of 3 (00:00, 03:00, …). */
data class HourMark(val x: Float, val major: Boolean, val millis: Long)

/**
 * Whole local hours inside the chart. Walking instants hour by hour keeps the marks correct on
 * days when daylight saving time skips or repeats an hour.
 */
fun hourMarks(points: List<GlucoseReading>, zone: ZoneId, width: Float): List<HourMark> {
    val range = chartRange(points)
    var hour = Instant.ofEpochMilli(range.startMillis).atZone(zone).truncatedTo(ChronoUnit.HOURS)
    if (hour.toInstant().toEpochMilli() < range.startMillis) hour = hour.plusHours(1)
    val marks = mutableListOf<HourMark>()
    while (hour.toInstant().toEpochMilli() <= range.endMillis) {
        val millis = hour.toInstant().toEpochMilli()
        marks += HourMark(range.xFor(millis, width), major = hour.hour % 3 == 0, millis = millis)
        hour = hour.plusHours(1)
    }
    return marks
}

/** A horizontal line at [value] (in the readings' unit), [y] from the top of the data area. */
data class ValueMark(val y: Float, val value: Double)

/** 2 mmol/L, or 40 mg/dL. */
private fun valueStepFor(unit: GlucoseUnit) = if (unit == GlucoseUnit.MMOL_L) 2.0 else 40.0

private fun ChartRange.marksEvery(step: Double, height: Float): List<ValueMark> {
    // A tiny epsilon keeps a value that sits exactly on an edge from flickering in or out.
    val first = ceil(minValue / step - 1e-9).toLong()
    val last = floor(maxValue / step + 1e-9).toLong()
    return (first..last)
        .map { it * step }
        .map { ValueMark(yFor(it, height), it) }
        .filter { it.y > 0f && it.y < height }
}

/**
 * Horizontal lines at every 2 mmol/L (every 40 mg/dL) inside the chart. When they would be
 * closer than [minGap] px, as on a small chart with a wide range, the step doubles until they
 * aren't. There is always at least one: when no multiple of the step falls inside (the range is
 * at least 2 mmol/L, but its edges don't count), the whole value nearest the middle is used.
 */
fun valueMarks(points: List<GlucoseReading>, height: Float, minGap: Float): List<ValueMark> {
    val range = chartRange(points)
    val span = range.maxValue - range.minValue
    if (span <= 0.0 || height <= 0f) return emptyList()
    var step = valueStepFor(points.last().unit)
    while (step / span * height < minGap) step *= 2
    val marks = range.marksEvery(step, height)
    if (marks.isNotEmpty()) return marks
    val middle = height / 2
    return range.marksEvery(valueStepFor(points.last().unit) / 2, height)
        .minByOrNull { kotlin.math.abs(it.y - middle) }
        ?.let { listOf(it) }
        .orEmpty()
}

/** The label of a value line: the values are always whole numbers (2, 4 … or 40, 80 …). */
fun ValueMark.label(): String = value.toLong().toString()

/**
 * The value lines that get a label. All of them when the labels fit between the lines;
 * otherwise only the one nearest the middle, so at least one line is always marked.
 */
fun labelledMarks(marks: List<ValueMark>, labelHeight: Float, height: Float): List<ValueMark> {
    val fits = marks.zipWithNext().all { (a, b) -> kotlin.math.abs(a.y - b.y) >= labelHeight }
    if (fits) return marks
    return listOfNotNull(marks.minByOrNull { kotlin.math.abs(it.y - height / 2) })
}
