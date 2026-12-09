package com.kent1ukr.cgm.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartReadingsTest {

    private val second = 1_000L
    private val start = 1_800_000_000_000L
    private val history = 100.0
    private val perMinute = 200.0

    private fun atSecond(seconds: Long, valueMgDl: Double = perMinute) = GlucoseReading(
        patientId = "p", timestampMillis = start + seconds * second, valueMgDl = valueMgDl,
        value = valueMgDl, unit = GlucoseUnit.MG_DL, trend = Trend.STABLE, isHigh = false, isLow = false,
    )

    private fun at(minutes: Long, valueMgDl: Double = perMinute) = atSecond(minutes * 60, valueMgDl)

    private fun secondsOf(readings: List<GlucoseReading>) = readings.map { (it.timestampMillis - start) / second }

    private fun minutesOf(readings: List<GlucoseReading>) = secondsOf(readings).map { it / 60 }

    @Test
    fun `history every 15 minutes is kept as it is`() {
        val readings = (0L..60L step 15).map { at(it, history) }
        assertEquals(listOf(0L, 15L, 30L, 45L, 60L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `where history and per-minute readings overlap, the history is drawn`() {
        val historyPoints = (0L..60L step 15).map { at(it, history) }
        // Stored every minute, 30 seconds off the history points, up to the newest at 70:30.
        val minutes = (0L..70L).map { atSecond(it * 60 + 30) }
        val drawn = chartReadings((historyPoints + minutes).sortedBy { it.timestampMillis })

        assertEquals(listOf(0L, 900L, 1800L, 2700L, 3600L, 4230L), secondsOf(drawn))
        assertEquals(List(5) { history } + perMinute, drawn.map { it.valueMgDl })
    }

    @Test
    fun `per-minute readings alone are drawn every 15 minutes, and the newest is always kept`() {
        assertEquals(listOf(0L, 15L, 30L, 45L, 50L), minutesOf(chartReadings((0L..50L).map { at(it) })))
    }

    @Test
    fun `after the last history point, per-minute readings continue every 15 minutes`() {
        val historyPoints = (0L..30L step 15).map { at(it, history) }
        val minutes = (31L..62L).map { at(it) }
        assertEquals(listOf(0L, 15L, 30L, 45L, 60L, 62L), minutesOf(chartReadings(historyPoints + minutes)))
    }

    @Test
    fun `the reading closest to 15 minutes later wins`() {
        // A history point 10 seconds early, between per-minute readings 40 and 20 seconds off.
        val readings = listOf(atSecond(0, history), atSecond(860), atSecond(890, history), atSecond(920), atSecond(1000))
        assertEquals(listOf(0L, 890L, 1000L), secondsOf(chartReadings(readings)))
    }

    @Test
    fun `the newest wins over a reading next to it`() {
        assertEquals(listOf(0L, 15L), minutesOf(chartReadings(listOf(at(0), at(14), at(15)))))
    }

    @Test
    fun `after a gap the first reading is kept`() {
        val readings = listOf(at(0), at(1), at(120), at(121), at(135), at(140))
        assertEquals(listOf(0L, 120L, 135L, 140L), minutesOf(chartReadings(readings)))
    }

    @Test
    fun `short lists are returned as they are`() {
        assertEquals(emptyList<Long>(), minutesOf(chartReadings(emptyList())))
        assertEquals(listOf(0L), minutesOf(chartReadings(listOf(at(0)))))
        assertEquals(listOf(0L, 1L), minutesOf(chartReadings(listOf(at(0), at(1)))))
    }
}
