package com.kent1ukr.cgm.core.data.remote.dto.response

import kotlinx.serialization.Serializable

@Serializable
data class LogbookResponse(
    val status: Int? = null,
    val data: List<GlucoseMeasurementDto>? = null,
    val ticket: AuthTicket? = null,
)
