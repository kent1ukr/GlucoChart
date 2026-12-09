package com.kent1ukr.glucochart.phone.ui.main

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GlucoseRangeTest {

    private fun reading(mgDl: Double, minutes: Long = 0) =
        GlucoseReading("p", minutes * 60_000, mgDl, mgDl, GlucoseUnit.MG_DL, Trend.STABLE, false, false)

    @Test
    fun `value is placed against the targets, bounds included in range`() {
        val graph = GlucoseGraph(listOf(reading(100.0)), targetLowMgDl = 70.0, targetHighMgDl = 180.0)
        assertEquals(BandKind.BELOW_TARGET, graph.bandOf(reading(69.0)))
        assertEquals(BandKind.IN_TARGET, graph.bandOf(reading(70.0)))
        assertEquals(BandKind.IN_TARGET, graph.bandOf(reading(180.0)))
        assertEquals(BandKind.ABOVE_TARGET, graph.bandOf(reading(181.0)))
        assertEquals(BandKind.IN_TARGET, graph.bandOf())
    }

    @Test
    fun `no band without both targets`() {
        assertNull(GlucoseGraph(listOf(reading(100.0)), targetLowMgDl = 70.0).bandOf())
        assertNull(GlucoseGraph(listOf(reading(100.0))).bandOf())
    }

    @Test
    fun `span is rounded to whole hours, at least one`() {
        assertEquals(12, GlucoseGraph(listOf(reading(100.0, 0), reading(100.0, 12 * 60 - 5))).spanHours())
        assertEquals(1, GlucoseGraph(listOf(reading(100.0))).spanHours())
    }
}
