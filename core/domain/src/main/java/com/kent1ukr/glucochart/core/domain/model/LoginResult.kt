package com.kent1ukr.glucochart.core.domain.model

sealed interface LoginResult {
    data class Success(
        val user: User,
        val token: String,
        val expiresAtEpochSeconds: Long?,
        /** The regional server the account lives on (e.g. "eu"); null for the global one. */
        val region: String? = null,
    ) : LoginResult {
        override fun toString(): String =
            "Success(user=${user.id}, token=***, expires=$expiresAtEpochSeconds, region=$region)"
    }

    /** The account lives on a regional server that can't be used (an invalid region name). */
    data class RegionRedirect(val region: String) : LoginResult

    /** LibreLinkUp no longer accepts the app version this app reports; an app update is needed. */
    data class AppVersionTooOld(val minimumVersion: String?) : LoginResult

    /**
     * The account must first accept updated documents (e.g. terms of use, [step] "tou") in the
     * LibreLinkUp app. The watch doesn't accept legal terms on the user's behalf.
     */
    data class TermsNotAccepted(val step: String?) : LoginResult

    data class Rejected(val status: Int?) : LoginResult

    data object NetworkError : LoginResult
}
