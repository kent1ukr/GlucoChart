package com.kent1ukr.glucochart.core.data.remote.dto.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ConnectionsResponse(
    val status: Int? = null,
    // An object instead of a list on errors (e.g. status 920); read as null then, so the status
    // still gets through.
    @Serializable(with = ConnectionListOrNull::class)
    val data: List<ConnectionDto>? = null,
    /** A refreshed auth ticket; the API sends one with most authenticated responses. */
    val ticket: AuthTicket? = null,
)

@Serializable
data class ConnectionDto(
    val id: String? = null,
    val patientId: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
    val targetLow: Double? = null,
    val targetHigh: Double? = null,
    val uom: Int? = null,
    val glucoseMeasurement: GlucoseMeasurementDto? = null,
)

@Serializable
data class GlucoseMeasurementDto(
    /** UTC, e.g. "5/21/2022 1:38:50 PM". */
    @SerialName("FactoryTimestamp") val factoryTimestamp: String? = null,
    /** Local time of the sharing phone, same format; the time zone is unknown. */
    @SerialName("Timestamp") val timestamp: String? = null,
    @SerialName("ValueInMgPerDl") val valueInMgPerDl: Double? = null,
    /** 1 falling fast, 2 falling, 3 stable, 4 rising, 5 rising fast. */
    @SerialName("TrendArrow") val trendArrow: Int? = null,
    @SerialName("MeasurementColor") val measurementColor: Int? = null,
    /** 0 = mmol/L, 1 = mg/dL; [value] is in this unit. */
    @SerialName("GlucoseUnits") val glucoseUnits: Int? = null,
    @SerialName("Value") val value: Double? = null,
    // In logbook entries these stay false even on alarm entries; use [type]/[alarmType] there.
    val isHigh: Boolean? = null,
    val isLow: Boolean? = null,
    /** Logbook: 1 = reading, 3 = alarm. Other responses use other values. */
    val type: Int? = null,
    /** Logbook alarms only: 1 = low, 2 = high. */
    val alarmType: Int? = null,
)
