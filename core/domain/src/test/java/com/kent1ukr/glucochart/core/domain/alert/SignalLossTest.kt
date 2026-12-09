package com.kent1ukr.glucochart.core.domain.alert

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Test

class SignalLossTest {

    private val minute = 60_000L
    private val measuredAt = 1_800_000_000_000L
    private fun reading(patientId: String = "p") = GlucoseReading(
        patientId = patientId, timestampMillis = measuredAt, valueMgDl = 100.0, value = 100.0,
        unit = GlucoseUnit.MG_DL, trend = Trend.STABLE, isHigh = false, isLow = false,
    )

    @Test
    fun `fires once the newest reading is older than 15 minutes`() {
        assertEquals(SignalCheck.Unchanged, checkSignalLoss(reading(), measuredAt + 15 * minute, alertedFor = null))
        assertEquals(SignalCheck.Lost, checkSignalLoss(reading(), measuredAt + 15 * minute + 1, alertedFor = null))
    }

    @Test
    fun `signalLossAt is the first moment that counts as lost`() {
        val at = signalLossAtMillis(reading())
        assertEquals(SignalCheck.Unchanged, checkSignalLoss(reading(), at - 1, alertedFor = null))
        assertEquals(SignalCheck.Lost, checkSignalLoss(reading(), at, alertedFor = null))
    }

    @Test
    fun `once per gap`() {
        assertEquals(SignalCheck.Unchanged, checkSignalLoss(reading(), measuredAt + 60 * minute, alertedFor = "p"))
    }

    @Test
    fun `fresh data after an alert restores`() {
        assertEquals(SignalCheck.Restored, checkSignalLoss(reading(), measuredAt + minute, alertedFor = "p"))
        assertEquals(SignalCheck.Unchanged, checkSignalLoss(reading(), measuredAt + minute, alertedFor = null))
    }

    @Test
    fun `another patient's stale data is a new gap`() {
        assertEquals(SignalCheck.Lost, checkSignalLoss(reading("q"), measuredAt + 20 * minute, alertedFor = "p"))
    }

    @Test
    fun `no reading at all is not a gap`() {
        assertEquals(SignalCheck.Unchanged, checkSignalLoss(null, measuredAt, alertedFor = null))
    }
}
