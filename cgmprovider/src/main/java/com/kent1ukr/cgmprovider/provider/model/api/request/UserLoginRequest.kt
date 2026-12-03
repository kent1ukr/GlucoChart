package com.kent1ukr.cgmprovider.provider.model.api.request

data class UserLoginRequest(
    val email: String,
    val password: String,
)