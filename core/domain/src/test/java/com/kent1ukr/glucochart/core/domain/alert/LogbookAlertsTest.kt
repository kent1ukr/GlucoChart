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
        val check = checkLogbook(listOf(entry(1), entry(30), entry(120)), seen = null, nowMillis = now)
        assertTrue(check.alerts.isEmpty())
        // Entries older than an hour can't alarm any more, so they aren't kept.
        assertEquals(setOf(entry(1).key, entry(30).key), check.seen)
    }

    @Test
    fun `an empty first logbook still sets a baseline, so its first entry is announced`() {
        val baseline = checkLogbook(emptyList(), seen = null, nowMillis = now)
        assertEquals(emptySet<LogbookEntryKey>(), baseline.seen)

        val next = checkLogbook(listOf(entry(2)), baseline.seen, now)
        assertEquals(1, next.alerts.size)
    }

    @Test
    fun `new entries are announced once, oldest first`() {
        val entries = listOf(entry(1, LogbookEntryKind.HIGH_ALARM), entry(3), entry(30))
        val check = checkLogbook(entries, seen = setOf(entry(30).key), nowMillis = now)

        assertEquals(listOf(minutesAgo(3), minutesAgo(1)), check.alerts.map { it.reading.timestampMillis })
        assertTrue(checkLogbook(entries, check.seen, now).alerts.isEmpty())
    }

    @Test
    fun `entries older than 15 minutes are recorded without an alarm`() {
        val check = checkLogbook(listOf(entry(16), entry(10)), seen = emptySet(), nowMillis = now)
        assertEquals(listOf(minutesAgo(10)), check.alerts.map { it.reading.timestampMillis })
        assertEquals(setOf(entry(16).key, entry(10).key), check.seen)
    }

    @Test
    fun `an entry uploaded late with an older time than a seen one is announced`() {
        val seen = checkLogbook(listOf(entry(2)), seen = emptySet(), nowMillis = now).seen
        val late = entry(5, LogbookEntryKind.LOW_ALARM)

        val check = checkLogbook(listOf(entry(2), late), seen, now)

        assertEquals(listOf(late), check.alerts)
    }

    @Test
    fun `a second entry at the same time but of another kind is announced`() {
        val seen = setOf(entry(2).key)
        val alarm = entry(2, LogbookEntryKind.HIGH_ALARM)

        assertEquals(listOf(alarm), checkLogbook(listOf(entry(2), alarm), seen, now).alerts)
    }

    @Test
    fun `the same entry listed twice is announced once`() {
        assertEquals(1, checkLogbook(listOf(entry(2), entry(2)), seen = emptySet(), nowMillis = now).alerts.size)
    }

    @Test
    fun `seen entries are forgotten after an hour, also when they left the logbook`() {
        val seen = setOf(entry(61).key, entry(59).key, entry(20).key)
        val check = checkLogbook(listOf(entry(1)), seen, now)
        assertEquals(setOf(entry(59).key, entry(20).key, entry(1).key), check.seen)
    }
}
