package com.kent1ukr.glucochart.core.data.remote.dto.response

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

private const val MG_DL_PER_MMOL_L = 18.0

private val API_TIMESTAMP: DateTimeFormatter = DateTimeFormatter.ofPattern("M/d/yyyy h:mm:ss a", Locale.US)

internal fun parseUtcTimestampMillis(value: String?): Long? = try {
    value?.let { LocalDateTime.parse(it.trim(), API_TIMESTAMP).toInstant(ZoneOffset.UTC).toEpochMilli() }
} catch (e: DateTimeParseException) {
    null
}

fun GlucoseMeasurementDto.toReading(patientId: String): GlucoseReading? {
    // FactoryTimestamp is UTC; Timestamp is the sharing phone's local time with no zone info.
    val timestamp = parseUtcTimestampMillis(factoryTimestamp) ?: return null
    val unit = if (glucoseUnits == 0) GlucoseUnit.MMOL_L else GlucoseUnit.MG_DL
    val mgDl = valueInMgPerDl
        ?: value?.let { if (unit == GlucoseUnit.MMOL_L) it * MG_DL_PER_MMOL_L else it }
        ?: return null
    val inUnit = value ?: if (unit == GlucoseUnit.MMOL_L) mgDl / MG_DL_PER_MMOL_L else mgDl
    return GlucoseReading(
        patientId = patientId,
        timestampMillis = timestamp,
        valueMgDl = mgDl,
        value = inUnit,
        unit = unit,
        trend = Trend.fromApi(trendArrow),
        isHigh = isHigh == true,
        isLow = isLow == true,
    )
}

fun GlucoseMeasurementDto.toLogbookEntry(patientId: String): LogbookEntry? {
    val reading = toReading(patientId) ?: return null
    val kind = when (type) {
        LOGBOOK_READING -> LogbookEntryKind.READING
        LOGBOOK_ALARM -> when (alarmType) {
            ALARM_LOW -> LogbookEntryKind.LOW_ALARM
            ALARM_HIGH -> LogbookEntryKind.HIGH_ALARM
            else -> LogbookEntryKind.OTHER
        }
        // Not seen in real responses yet; shown with a neutral label rather than hidden.
        else -> LogbookEntryKind.OTHER
    }
    return LogbookEntry(reading, kind)
}

private const val LOGBOOK_READING = 1
private const val LOGBOOK_ALARM = 3
private const val ALARM_LOW = 1
private const val ALARM_HIGH = 2
