package com.kent1ukr.cgmprovider.domain.model

sealed interface LoginResult {
    data class Success(
        val user: User,
        val token: String,
        val expiresAtEpochSeconds: Long?,
    ) : LoginResult {
        override fun toString(): String = "Success(user=${user.id}, token=***, expires=$expiresAtEpochSeconds)"
    }

    data class RegionRedirect(val region: String) : LoginResult

    data class Rejected(val status: Int?) : LoginResult

    data object NetworkError : LoginResult
}
