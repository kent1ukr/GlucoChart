package com.kent1ukr.glucochart.core.domain.alert

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LogbookAlertsTest {

    private val now = 1_800_000_000_000L
    private fun minutesAgo(minutes: Long) = now - minutes * 60_000

    private fun entry(minutesAgo: Long, kind: LogbookEntryKind = LogbookEntryKind.READING) = LogbookEntry(
        GlucoseReading("p", minutesAgo(minutesAgo), 100.0, 5.6, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
        kind,
    )

    @Test
    fun `entry kinds map to the three alert types`() {
        assertEquals(GlucoseAlertType.NORMAL, LogbookEntryKind.READING.alertType())
        assertEquals(GlucoseAlertType.LOW, LogbookEntryKind.LOW_ALARM.alertType())
        assertEquals(GlucoseAlertType.HIGH, LogbookEntryKind.HIGH_ALARM.alertType())
        assertEquals(GlucoseAlertType.NORMAL, LogbookEntryKind.OTHER.alertType())
    }

    @Test
    fun `the first check only records a baseline`() {
        val check = checkLogbook(listOf(entry(1), entry(30)), seenUntilMillis = null, nowMillis = now)
        assertTrue(check.alerts.isEmpty())
        assertEquals(minutesAgo(1), check.seenUntilMillis)
    }

    @Test
    fun `an empty first logbook still sets a baseline, so its first entry is announced`() {
        val baseline = checkLogbook(emptyList(), seenUntilMillis = null, nowMillis = now)
        assertEquals(0L, baseline.seenUntilMillis)

        val next = checkLogbook(listOf(entry(2)), baseline.seenUntilMillis, now)
        assertEquals(1, next.alerts.size)
    }

    @Test
    fun `new entries are announced once, oldest first`() {
        val entries = listOf(entry(1, LogbookEntryKind.HIGH_ALARM), entry(3), entry(30))
        val check = checkLogbook(entries, seenUntilMillis = minutesAgo(30), nowMillis = now)

        assertEquals(listOf(minutesAgo(3), minutesAgo(1)), check.alerts.map { it.reading.timestampMillis })
        assertEquals(minutesAgo(1), check.seenUntilMillis)
        assertTrue(checkLogbook(entries, check.seenUntilMillis, now).alerts.isEmpty())
    }

    @Test
    fun `entries older than 15 minutes are recorded without an alarm`() {
        val check = checkLogbook(listOf(entry(16), entry(10)), seenUntilMillis = minutesAgo(60), nowMillis = now)
        assertEquals(listOf(minutesAgo(10)), check.alerts.map { it.reading.timestampMillis })
        assertEquals(minutesAgo(10), check.seenUntilMillis)
    }

    @Test
    fun `the baseline never moves back`() {
        val check = checkLogbook(listOf(entry(30)), seenUntilMillis = minutesAgo(5), nowMillis = now)
        assertEquals(minutesAgo(5), check.seenUntilMillis)
    }
}
