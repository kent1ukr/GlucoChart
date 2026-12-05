package com.kent1ukr.cgm.core.domain.model

enum class LogbookEntryKind { READING, LOW_ALARM, HIGH_ALARM, OTHER }

data class LogbookEntry(
    val reading: GlucoseReading,
    val kind: LogbookEntryKind,
)
