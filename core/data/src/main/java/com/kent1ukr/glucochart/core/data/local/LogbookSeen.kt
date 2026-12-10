package com.kent1ukr.glucochart.core.data.local

import com.kent1ukr.glucochart.core.domain.alert.LogbookEntryKey
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind

/**
 * Stores the seen logbook entries in one session column: "time:KIND" pairs joined by commas,
 * e.g. "1800000000000:HIGH_ALARM,1800000060000:READING". The set holds the last hour only, so it
 * stays a few entries long.
 */
object LogbookSeen {

    fun encode(seen: Set<LogbookEntryKey>): String =
        seen.sortedBy { it.timestampMillis }.joinToString(",") { "${it.timestampMillis}:${it.kind.name}" }

    /**
     * Null for a value that can't be read: the next check then sets a new baseline instead of
     * alarming for entries it may already have announced.
     */
    fun decode(value: String): Set<LogbookEntryKey>? {
        if (value.isEmpty()) return emptySet()
        return value.split(",").map { item ->
            val time = item.substringBefore(":", missingDelimiterValue = "").toLongOrNull() ?: return null
            val kind = LogbookEntryKind.entries.firstOrNull { it.name == item.substringAfter(":") } ?: return null
            LogbookEntryKey(time, kind)
        }.toSet()
    }
}
