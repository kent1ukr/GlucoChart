package com.kent1ukr.glucochart.phone.widget

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {

    private val now = 1_800_000_000_000L
    private fun reading(minutesAgo: Long, mgDl: Double = 140.0) = GlucoseReading(
        "p", now - minutesAgo * 60_000, mgDl, mgDl / 18, GlucoseUnit.MMOL_L, Trend.RISING, false, false,
    )
    private fun graph(latest: GlucoseReading) = GlucoseGraph(listOf(latest), targetLowMgDl = 70.0, targetHighMgDl = 180.0)

    @Test
    fun `current reading shows value, arrow, unit and range`() {
        val r = reading(2)
        val state = WidgetState.SignedIn("Anna", r, graph(r), now)
        assertFalse(state.stale)
        assertEquals("7.8", state.valueText)
        assertEquals("↗", state.trendArrow)
        assertEquals("mmol/L", state.unitText)
        assertEquals(BandKind.IN_TARGET, state.band)
        assertEquals(120_000L, state.ageMillis)
    }

    @Test
    fun `an old reading turns into dashes with its age and no range`() {
        val r = reading(16, mgDl = 60.0)
        val state = WidgetState.SignedIn("Anna", r, graph(r), now)
        assertTrue(state.stale)
        assertEquals(WidgetState.NO_VALUE, state.valueText)
        assertEquals("", state.trendArrow)
        assertEquals("", state.unitText)
        assertNull(state.band)
        assertEquals(16 * 60_000L, state.ageMillis)
    }

    @Test
    fun `no data yet`() {
        val state = WidgetState.SignedIn("Anna", null, null, now)
        assertFalse(state.hasData)
        assertFalse(state.stale)
        assertEquals(WidgetState.NO_VALUE, state.valueText)
        assertNull(state.ageMillis)
    }

    @Test
    fun `range is below or above the targets`() {
        val low = reading(1, mgDl = 60.0)
        assertEquals(BandKind.BELOW_TARGET, WidgetState.SignedIn(null, low, graph(low), now).band)
        val high = reading(1, mgDl = 250.0)
        assertEquals(BandKind.ABOVE_TARGET, WidgetState.SignedIn(null, high, graph(high), now).band)
        assertNull(WidgetState.SignedIn(null, high, null, now).band)
    }
}
