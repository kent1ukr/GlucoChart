package com.kent1ukr.glucochart.core.data.remote.dto.request

import kotlinx.serialization.Serializable

@Serializable
data class UserLoginRequest(
    val email: String,
    val password: String,
)
