package com.kent1ukr.cgm.core.domain.model

sealed interface LoginResult {
    data class Success(
        val user: User,
        val token: String,
        val expiresAtEpochSeconds: Long?,
    ) : LoginResult {
        override fun toString(): String = "Success(user=${user.id}, token=***, expires=$expiresAtEpochSeconds)"
    }

    data class RegionRedirect(val region: String) : LoginResult

    /**
     * The account must first accept updated documents (e.g. terms of use, [step] "tou") in the
     * LibreLinkUp app. The watch doesn't accept legal terms on the user's behalf.
     */
    data class TermsNotAccepted(val step: String?) : LoginResult

    data class Rejected(val status: Int?) : LoginResult

    data object NetworkError : LoginResult
}
