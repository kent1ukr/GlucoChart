package com.kent1ukr.cgmprovider.provider.model.api.request

import kotlinx.serialization.Serializable

@Serializable
data class UserLoginRequest(
    val email: String,
    val password: String,
)
