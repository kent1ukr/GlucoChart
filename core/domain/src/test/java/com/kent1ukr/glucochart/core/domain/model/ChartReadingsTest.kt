package com.kent1ukr.glucochart.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartReadingsTest {

    private val second = 1_000L

    /** On the 15-minute clock grid, so per-minute readings alone line up with whole minutes below. */
    private val start = 1_800_000_000_000L
    private val historyValue = 100.0
    private val minuteValue = 200.0

    /** A history point: LibreLinkUp's graphData has no trend arrow. */
    private fun history(minutes: Long, offsetSeconds: Long = 0) =
        reading(minutes * 60 + offsetSeconds, historyValue, Trend.UNKNOWN)

    /** A reading stored by the minute-by-minute updates, which carry a trend. */
    private fun live(minutes: Long, offsetSeconds: Long = 0) =
        reading(minutes * 60 + offsetSeconds, minuteValue, Trend.STABLE)

    private fun reading(seconds: Long, valueMgDl: Double, trend: Trend) = GlucoseReading(
        patientId = "p", timestampMillis = start + seconds * second, valueMgDl = valueMgDl,
        value = valueMgDl, unit = GlucoseUnit.MG_DL, trend = trend, isHigh = false, isLow = false,
    )

    private fun secondsOf(readings: List<GlucoseReading>) = readings.map { (it.timestampMillis - start) / second }

    private fun minutesOf(readings: List<GlucoseReading>) = secondsOf(readings).map { it / 60 }

    private fun sorted(vararg parts: List<GlucoseReading>) = parts.toList().flatten().sortedBy { it.timestampMillis }

    @Test
    fun `history every 15 minutes is kept as it is`() {
        val readings = (0L..60L step 15).map { history(it) } + live(61)
        assertEquals(listOf(0L, 15L, 30L, 45L, 60L, 61L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `where history and per-minute readings overlap, the history is drawn`() {
        val readings = sorted((0L..60L step 15).map { history(it) }, (0L..70L).map { live(it, offsetSeconds = 30) })
        val drawn = chartReadings(readings)

        assertEquals(listOf(0L, 900L, 1800L, 2700L, 3600L, 4230L), secondsOf(drawn))
        assertEquals(List(5) { historyValue } + minuteValue, drawn.map { it.valueMgDl })
    }

    @Test
    fun `a window that starts on a per-minute reading still draws the history`() {
        // After 12 hours of updates the oldest reading in the window is a per-minute one.
        val readings = sorted((15L..60L step 15).map { history(it) }, (6L..70L).map { live(it, offsetSeconds = 30) })
        val drawn = chartReadings(readings)

        assertEquals(listOf(390L, 900L, 1800L, 2700L, 3600L, 4230L), secondsOf(drawn))
        assertEquals(listOf(minuteValue) + List(4) { historyValue } + minuteValue, drawn.map { it.valueMgDl })
    }

    @Test
    fun `the same points are drawn as the window moves on`() {
        val all = sorted((15L..60L step 15).map { history(it) }, (0L..70L).map { live(it, offsetSeconds = 30) })
        val drawn = (0..10).map { dropped -> chartReadings(all.drop(dropped)) }
        // Apart from the oldest slot, which the window cuts, every update draws the same points.
        fun fromFirstHistory(points: List<GlucoseReading>) = points.filter { it.timestampMillis >= start + 15 * 60 * second }
        drawn.forEach { assertEquals(fromFirstHistory(drawn.first()), fromFirstHistory(it)) }
    }

    @Test
    fun `per-minute readings alone are drawn every 15 minutes, on the clock`() {
        assertEquals(listOf(0L, 15L, 30L, 45L, 50L), minutesOf(chartReadings((0L..50L).map { live(it) })))
        // A minute later the window starts at minute 1; the points after the first stay put.
        assertEquals(listOf(1L, 15L, 30L, 45L, 51L), minutesOf(chartReadings((1L..51L).map { live(it) })))
    }

    @Test
    fun `after the last history point, per-minute readings continue every 15 minutes`() {
        val readings = sorted((0L..30L step 15).map { history(it) }, (31L..62L).map { live(it) })
        assertEquals(listOf(0L, 15L, 30L, 45L, 60L, 62L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `a history point wins its slot even off the middle`() {
        // An older history point 3 minutes off (another sensor's timing) beats a per-minute reading
        // on the middle of its slot.
        val readings = listOf(live(0), history(3), live(15), history(30), live(31))
        assertEquals(listOf(3L, 15L, 30L, 31L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `the newest reading is always drawn, once`() {
        assertEquals(listOf(0L, 15L, 16L), minutesOf(chartReadings(listOf(history(0), history(15), live(16)))))
        val drawn = chartReadings(listOf(history(0), live(14), live(15)))
        assertEquals(listOf(0L, 15L), minutesOf(drawn))
        assertTrue(drawn.distinct().size == drawn.size)
    }

    @Test
    fun `after a gap the readings on both sides are kept`() {
        val readings = listOf(live(0), live(1), live(120), live(121), live(135), live(140))
        assertEquals(listOf(0L, 120L, 135L, 140L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `short lists are returned as they are`() {
        assertEquals(emptyList<Long>(), minutesOf(chartReadings(emptyList())))
        assertEquals(listOf(0L), minutesOf(chartReadings(listOf(live(0)))))
        assertEquals(listOf(0L, 1L), minutesOf(chartReadings(listOf(live(0), live(1)))))
    }
}
