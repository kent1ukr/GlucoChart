package com.kent1ukr.cgmprovider.domain.alert

import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertType.HIGH
import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertType.LOW
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.domain.model.GlucoseUnit
import com.kent1ukr.cgmprovider.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Test

class GlucoseAlertsTest {

    private fun reading(minute: Long, high: Boolean = false, low: Boolean = false) = GlucoseReading(
        patientId = "p", timestampMillis = minute * 60_000, valueMgDl = 100.0, value = 100.0,
        unit = GlucoseUnit.MG_DL, trend = Trend.STABLE, isHigh = high, isLow = low,
    )

    @Test
    fun `false to true raises`() {
        assertEquals(setOf(HIGH), alertChanges(reading(1), reading(2, high = true)).raise)
        assertEquals(setOf(LOW), alertChanges(reading(1), reading(2, low = true)).raise)
    }

    @Test
    fun `unchanged flag does not raise`() {
        assertEquals(emptySet<GlucoseAlertType>(), alertChanges(reading(1, high = true), reading(2, high = true)).raise)
        assertEquals(emptySet<GlucoseAlertType>(), alertChanges(reading(1, low = true), reading(2, low = true)).raise)
        assertEquals(emptySet<GlucoseAlertType>(), alertChanges(reading(1), reading(2)).raise)
    }

    @Test
    fun `no previous reading never raises`() {
        assertEquals(emptySet<GlucoseAlertType>(), alertChanges(null, reading(1, high = true)).raise)
    }

    @Test
    fun `low straight to high raises high and clears low`() {
        val changes = alertChanges(reading(1, low = true), reading(2, high = true))
        assertEquals(setOf(HIGH), changes.raise)
        assertEquals(setOf(LOW), changes.clear)
    }

    @Test
    fun `back to normal clears both`() {
        assertEquals(setOf(HIGH, LOW), alertChanges(reading(1, high = true), reading(2)).clear)
    }

    @Test
    fun `same or older measurement changes nothing`() {
        val same = alertChanges(reading(2), reading(2, high = true))
        assertEquals(AlertChanges(emptySet(), emptySet()), same)
        assertEquals(AlertChanges(emptySet(), emptySet()), alertChanges(reading(3), reading(2, high = true)))
    }
}
