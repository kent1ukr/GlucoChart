package com.kent1ukr.cgm.core.data.remote.dto.request

import kotlinx.serialization.Serializable

@Serializable
data class UserLoginRequest(
    val email: String,
    val password: String,
)
