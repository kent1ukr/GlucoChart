package com.kent1ukr.glucochart.core.data.remote.dto.response

import kotlinx.serialization.Serializable

@Serializable
data class GraphResponse(
    val status: Int? = null,
    val data: GraphDataDto? = null,
    val ticket: AuthTicket? = null,
)

@Serializable
data class GraphDataDto(
    val connection: ConnectionDto? = null,
    /** History in 15-minute steps; the newest measurement is only in connection.glucoseMeasurement. */
    val graphData: List<GlucoseMeasurementDto>? = null,
)
