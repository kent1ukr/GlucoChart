package com.kent1ukr.cgmprovider.domain.model

sealed interface LoginResult {
    data class Success(
        val user: User,
        val token: String,
        val expiresAtEpochSeconds: Long?,
    ) : LoginResult {
        override fun toString(): String = "Success(user=${user.id}, token=***, expires=$expiresAtEpochSeconds)"
    }

    /** The account lives in another LibreView region; requests must go to that region's host. */
    data class RegionRedirect(val region: String) : LoginResult

    /** The server answered but refused the login (wrong credentials, unexpected status, bad payload). */
    data class Rejected(val status: Int?) : LoginResult

    /** No answer from the server (offline, timeout, DNS…). */
    data object NetworkError : LoginResult
}
