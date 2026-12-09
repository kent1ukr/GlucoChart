package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import kotlinx.coroutines.flow.StateFlow

interface SessionRepository {
    val state: StateFlow<SessionState>

    /**
     * Why the app last signed out by itself; null after a manual sign-out or a new sign-in.
     * Kept in memory only, so a process restart forgets it.
     */
    val signOutReason: StateFlow<SignOutReason?>

    suspend fun restore()

    suspend fun start(success: LoginResult.Success, persistent: Boolean)

    /**
     * Swaps in a new token from a silent sign-in of the same user. Unlike [start], the patients,
     * the selection, the readings and the logbook baseline are kept. Does nothing when signed out.
     */
    suspend fun renew(success: LoginResult.Success)

    suspend fun updateToken(token: String, expiresAtEpochSeconds: Long?)

    suspend fun endIfNotPersistent()

    /** Signs out and deletes the session's data; [reason] is set when the app does it by itself. */
    suspend fun clear(reason: SignOutReason? = null)
}

/** Synchronous access to the current token for OkHttp interceptors (they run off the main thread). */
interface AuthTokenProvider {
    fun currentToken(): String?

    fun currentAccountId(): String?

    /** The regional server of the signed-in account; null for the global one. */
    fun currentRegion(): String?
}
