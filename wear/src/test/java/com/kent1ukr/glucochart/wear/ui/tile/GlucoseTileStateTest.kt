package com.kent1ukr.glucochart.wear.ui.tile

import com.kent1ukr.glucochart.core.android.text.ReadingAge
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlucoseTileStateTest {

    private val now = 1_800_000_000_000L
    private val minute = 60_000L

    private fun reading(ageMinutes: Long, value: Double = 7.8, trend: Trend = Trend.RISING) = GlucoseReading(
        patientId = "p", timestampMillis = now - ageMinutes * minute, valueMgDl = value * 18, value = value,
        unit = GlucoseUnit.MMOL_L, trend = trend, isHigh = false, isLow = false,
    )

    private fun loaded(reading: GlucoseReading?, graph: GlucoseGraph? = null) =
        GlucoseTileState.Loaded(patientName = "Anna", reading = reading, graph = graph, nowMillis = now)

    @Test
    fun `a current reading shows value, trend and unit`() {
        val state = loaded(reading(ageMinutes = 2))
        assertFalse(state.stale)
        assertEquals("7.8 ↗", state.valueText)
        assertEquals("mmol/L", state.unitText)
        assertEquals(ReadingAge.Minutes(2), state.age)
    }

    @Test
    fun `an unknown trend leaves no trailing space`() {
        assertEquals("7.8", loaded(reading(ageMinutes = 2, trend = Trend.UNKNOWN)).valueText)
    }

    @Test
    fun `a stale reading hides the value but keeps its age`() {
        val state = loaded(reading(ageMinutes = 16))
        assertTrue(state.stale)
        assertEquals(GlucoseTileState.NO_VALUE, state.valueText)
        assertNull(state.unitText)
        assertEquals(ReadingAge.Minutes(16), state.age)
    }

    @Test
    fun `no reading means no value and no age`() {
        val state = loaded(null)
        assertEquals(GlucoseTileState.NO_VALUE, state.valueText)
        assertNull(state.age)
    }

    @Test
    fun `age is just now, minutes or hours`() {
        assertEquals(ReadingAge.JustNow, ReadingAge.of(59_000))
        assertEquals(ReadingAge.Minutes(59), ReadingAge.of(59 * minute))
        assertEquals(ReadingAge.Hours(2), ReadingAge.of(150 * minute))
    }

    @Test
    fun `the chart version changes with the drawn data`() {
        val first = GlucoseGraph(listOf(reading(30), reading(15)), 70.0, 180.0)
        val newer = GlucoseGraph(listOf(reading(30), reading(15), reading(1)), 70.0, 180.0)
        val otherTargets = GlucoseGraph(listOf(reading(30), reading(15)), 72.0, 180.0)

        val version = loaded(reading(15), first).resourcesVersion
        assertEquals(version, loaded(reading(15), first).resourcesVersion)
        assertNotEquals(version, loaded(reading(1), newer).resourcesVersion)
        assertNotEquals(version, loaded(reading(15), otherTargets).resourcesVersion)
        assertEquals(GlucoseTileState.NO_CHART_VERSION, loaded(reading(15)).resourcesVersion)
    }
}
