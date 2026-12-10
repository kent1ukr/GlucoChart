package com.kent1ukr.glucochart.core.data.local

import com.kent1ukr.glucochart.core.domain.alert.LogbookEntryKey
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogbookSeenTest {

    @Test
    fun `a set survives encoding, oldest first`() {
        val seen = setOf(
            LogbookEntryKey(1_800_000_060_000, LogbookEntryKind.READING),
            LogbookEntryKey(1_800_000_000_000, LogbookEntryKind.HIGH_ALARM),
            LogbookEntryKey(1_800_000_000_000, LogbookEntryKind.READING),
        )
        val encoded = LogbookSeen.encode(seen)
        assertEquals(
            "1800000000000:HIGH_ALARM,1800000000000:READING,1800000060000:READING",
            encoded.split(",").sortedBy { it }.joinToString(","),
        )
        assertEquals(seen, LogbookSeen.decode(encoded))
    }

    @Test
    fun `an empty set is an empty string, not null`() {
        assertEquals("", LogbookSeen.encode(emptySet()))
        assertEquals(emptySet<LogbookEntryKey>(), LogbookSeen.decode(""))
    }

    @Test
    fun `a value that can't be read is null`() {
        listOf("garbage", "1:NOPE", "x:READING", "1800000000000:READING,", ":READING").forEach {
            assertNull(it, LogbookSeen.decode(it))
        }
    }
}
