package com.kent1ukr.glucochart.core.presentation.chart

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Test

class ChartMathTest {

    private fun reading(minute: Long, value: Double, unit: GlucoseUnit = GlucoseUnit.MMOL_L) = GlucoseReading(
        patientId = "p", timestampMillis = minute * 60_000, valueMgDl = value * 18, value = value,
        unit = unit, trend = Trend.STABLE, isHigh = false, isLow = false,
    )

    @Test
    fun `vertical range is lowest minus 1 to highest plus 1 mmol per litre`() {
        val range = chartRange(listOf(reading(0, 6.1), reading(15, 10.1), reading(30, 8.2)))
        assertEquals(5.1, range.minValue, 1e-9)
        assertEquals(11.1, range.maxValue, 1e-9)
    }

    @Test
    fun `mg per dl uses the same margin, 18 mg per dl`() {
        val range = chartRange(listOf(reading(0, 110.0, GlucoseUnit.MG_DL), reading(15, 182.0, GlucoseUnit.MG_DL)))
        assertEquals(92.0, range.minValue, 1e-9)
        assertEquals(200.0, range.maxValue, 1e-9)
    }

    @Test
    fun `oldest on the left edge, newest on the right edge, x by time`() {
        // 15-minute history, then the latest measurement 4 minutes later.
        val points = chartPoints(listOf(reading(0, 6.0), reading(15, 7.0), reading(19, 8.0)), width = 190f, height = 100f)
        assertEquals(0f, points.first().x, 1e-4f)
        assertEquals(150f, points[1].x, 1e-4f)
        assertEquals(190f, points.last().x, 1e-4f)
    }

    @Test
    fun `lowest value sits 1 mmol per litre above the bottom, highest 1 below the top`() {
        // Range 5..9, height 100 -> 25 px per mmol/L.
        val points = chartPoints(listOf(reading(0, 6.0), reading(15, 8.0)), width = 100f, height = 100f)
        assertEquals(75f, points[0].y, 1e-4f)
        assertEquals(25f, points[1].y, 1e-4f)
    }

    @Test
    fun `a single point or equal values still draw inside the chart`() {
        val single = chartPoints(listOf(reading(0, 7.0)), width = 100f, height = 100f).single()
        assertEquals(100f, single.x, 1e-4f) // on the right edge
        assertEquals(50f, single.y, 1e-4f) // centred: range 6..8

        val flat = chartPoints(listOf(reading(0, 7.0), reading(15, 7.0)), width = 100f, height = 100f)
        assertEquals(listOf(50f, 50f), flat.map { it.y })
    }

    // --- bands ---

    @Test
    fun `bands split at the targets, converted to mmol per litre`() {
        // Values 4..9 -> range 3..10, height 70 -> 10 px per mmol/L. Targets 70/180 mg/dL = 3.89/10.0.
        val bands = chartBands(listOf(reading(0, 4.0), reading(15, 9.0)), 70.0, 180.0, height = 70f)
        assertEquals(listOf(BandKind.BELOW_TARGET, BandKind.IN_TARGET), bands.map { it.kind })
        val below = bands[0]
        assertEquals(70f - (70.0 / 18 - 3).toFloat() * 10f, below.top, 1e-3f)
        assertEquals(70f, below.bottom, 1e-3f)
        assertEquals(0f, bands[1].top, 1e-3f) // target high (10.0) is exactly the chart top
    }

    @Test
    fun `targets outside the chart range hide their bands`() {
        // Values 6..8 -> range 5..9: target low (3.9) is below, target high (10.0) above.
        val bands = chartBands(listOf(reading(0, 6.0), reading(15, 8.0)), 70.0, 180.0, height = 100f)
        assertEquals(listOf(ChartBand(BandKind.IN_TARGET, top = 0f, bottom = 100f)), bands)
    }

    @Test
    fun `high values show the yellow band above target`() {
        // Values 9..13 -> range 8..14, target high 10.0 -> 4 mmol/L from the top.
        val bands = chartBands(listOf(reading(0, 9.0), reading(15, 13.0)), 70.0, 180.0, height = 60f)
        val above = bands.single { it.kind == BandKind.ABOVE_TARGET }
        assertEquals(0f, above.top, 1e-3f)
        assertEquals(40f, above.bottom, 1e-3f)
    }

    @Test
    fun `no bands without targets`() {
        assertEquals(emptyList<ChartBand>(), chartBands(listOf(reading(0, 6.0)), null, 180.0, height = 100f))
    }

    @Test
    fun `mg per dl targets are used as they are`() {
        // Values 100..160 mg/dL -> range 82..178, target high 180 is above it.
        val bands = chartBands(
            listOf(reading(0, 100.0, GlucoseUnit.MG_DL), reading(15, 160.0, GlucoseUnit.MG_DL)), 90.0, 180.0, height = 96f,
        )
        assertEquals(listOf(BandKind.BELOW_TARGET, BandKind.IN_TARGET), bands.map { it.kind })
        assertEquals(96f - 8f, bands[0].top, 1e-3f)
    }

    // --- hour marks ---

    private val utc = java.time.ZoneId.of("UTC")
    private fun at(iso: String, value: Double = 7.0) = GlucoseReading(
        patientId = "p", timestampMillis = java.time.Instant.parse(iso).toEpochMilli(), valueMgDl = value * 18,
        value = value, unit = GlucoseUnit.MMOL_L, trend = Trend.STABLE, isHigh = false, isLow = false,
    )

    @Test
    fun `every whole hour is marked, multiples of 3 are major`() {
        val marks = hourMarks(listOf(at("2026-12-03T01:30:00Z"), at("2026-12-03T07:10:00Z")), utc, width = 340f)
        // 02:00 .. 07:00
        assertEquals(listOf(false, true, false, false, true, false), marks.map { it.major })
        assertEquals(30f, marks.first().x, 1e-3f) // 1 px per minute: 02:00 is 30 min after the start
    }

    @Test
    fun `a window starting exactly on the hour includes that hour`() {
        val marks = hourMarks(listOf(at("2026-12-03T03:00:00Z"), at("2026-12-03T04:00:00Z")), utc, width = 100f)
        assertEquals(listOf(0f to true, 100f to false), marks.map { it.x to it.major })
        assertEquals(java.time.Instant.parse("2026-12-03T03:00:00Z").toEpochMilli(), marks.first().millis)
    }

    @Test
    fun `hours are local to the watch time zone`() {
        // 02:30-03:30 UTC is 03:30-04:30 in Amsterdam (CET): only 04:00 local, not a major hour.
        val marks = hourMarks(
            listOf(at("2026-12-03T02:30:00Z"), at("2026-12-03T03:30:00Z")), java.time.ZoneId.of("Europe/Amsterdam"), width = 60f,
        )
        assertEquals(listOf(30f to false), marks.map { it.x to it.major })
    }

    @Test
    fun `daylight saving day keeps one mark per real hour`() {
        // 2026-03-29 in Amsterdam: clocks jump from 02:00 to 03:00, so 02:00 local never happens.
        // 00:30-02:30 UTC is 01:30 CET .. 04:30 CEST.
        val marks = hourMarks(
            listOf(at("2026-03-29T00:30:00Z"), at("2026-03-29T02:30:00Z")), java.time.ZoneId.of("Europe/Amsterdam"), width = 120f,
        )
        // 01:00 UTC = 03:00 CEST (major), 02:00 UTC = 04:00 CEST.
        assertEquals(listOf(30f to true, 90f to false), marks.map { it.x to it.major })
    }

    // --- value lines ---

    @Test
    fun `a line at every 2 mmol per litre inside the chart`() {
        // Range 5.1..11.1, height 600 -> 100 px per mmol/L.
        val marks = valueMarks(listOf(reading(0, 6.1), reading(15, 10.1)), height = 600f, minGap = 8f)
        assertEquals(listOf(6.0, 8.0, 10.0), marks.map { it.value })
        assertEquals(510f, marks.first().y, 1e-3f)
        assertEquals(110f, marks.last().y, 1e-3f)
    }

    @Test
    fun `mg per dl lines every 40 mg per dl`() {
        // Range 92..200.
        val marks = valueMarks(
            listOf(reading(0, 110.0, GlucoseUnit.MG_DL), reading(15, 182.0, GlucoseUnit.MG_DL)),
            height = 1000f, minGap = 8f,
        )
        assertEquals(listOf(120.0, 160.0), marks.map { it.value }) // 200 sits on the top edge
    }

    @Test
    fun `crowded lines double their step`() {
        // Range 1..21 in 50 px: 2.5 px per mmol/L, so every 4 mmol/L (10 px).
        val marks = valueMarks(listOf(reading(0, 2.0), reading(15, 20.0)), height = 50f, minGap = 8f)
        assertEquals(listOf(4.0, 8.0, 12.0, 16.0, 20.0), marks.map { it.value })
    }

    @Test
    fun `with no even value inside, the whole value in the middle gets the line`() {
        // Range 4..6: 4 and 6 sit on the edges, so 5 is used.
        val marks = valueMarks(listOf(reading(0, 5.0), reading(15, 5.0)), height = 100f, minGap = 8f)
        assertEquals(listOf(5.0), marks.map { it.value })
    }
}
