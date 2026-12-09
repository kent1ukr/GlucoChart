package com.kent1ukr.glucochart.core.domain.model

/** Why the app signed the user out by itself; shown so the user knows what to do. */
enum class SignOutReason {
    /** The token stopped working and there were no stored credentials to sign in again with. */
    SESSION_EXPIRED,

    /** Signing in again with the stored password was rejected, e.g. it was changed on the phone. */
    PASSWORD_CHANGED,

    /** LibreLinkUp asks for new terms to be accepted in its own app. */
    TERMS_NOT_ACCEPTED,

    /** LibreLinkUp rejects the app version this app reports; signing in again needs an update. */
    APP_VERSION_TOO_OLD,
}
