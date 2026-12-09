package com.kent1ukr.glucochart.wear.ui.complication

import com.kent1ukr.glucochart.core.domain.model.longText
import com.kent1ukr.glucochart.core.domain.model.shortText
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class GlucoseComplicationStateTest {

    private val now = 1_000_000_000_000L
    private fun reading(ageMinutes: Long, unit: GlucoseUnit = GlucoseUnit.MMOL_L, trend: Trend = Trend.RISING) = GlucoseReading(
        patientId = "p", timestampMillis = now - TimeUnit.MINUTES.toMillis(ageMinutes),
        valueMgDl = 140.0, value = if (unit == GlucoseUnit.MMOL_L) 7.77 else 140.0,
        unit = unit, trend = trend, isHigh = false, isLow = false,
    )

    @Test
    fun `state selection`() {
        assertEquals(GlucoseComplicationState.SignedOut, GlucoseComplicationState.of(false, reading(1), now))
        assertEquals(GlucoseComplicationState.NoData, GlucoseComplicationState.of(true, null, now))
        val fresh = reading(14)
        assertEquals(GlucoseComplicationState.Current(fresh), GlucoseComplicationState.of(true, fresh, now))
        val old = reading(16)
        assertEquals(GlucoseComplicationState.Stale(old), GlucoseComplicationState.of(true, old, now))
    }

    @Test
    fun `the log line has the state and age, not the patient or the value`() {
        assertEquals("SignedOut", GlucoseComplicationState.SignedOut.describe(now))
        assertEquals("NoData", GlucoseComplicationState.NoData.describe(now))
        assertEquals("Current(age=120s)", GlucoseComplicationState.Current(reading(2)).describe(now))
        val stale = GlucoseComplicationState.Stale(reading(20).copy(patientId = "patient-123")).describe(now)
        assertEquals("Stale(age=1200s)", stale)
    }

    @Test
    fun `texts`() {
        assertEquals("7.8↗", reading(1).shortText())
        assertEquals("7.8 ↗ mmol/L", reading(1).longText())
        assertEquals("140 mg/dL", reading(1, GlucoseUnit.MG_DL, Trend.UNKNOWN).longText())
    }
}
