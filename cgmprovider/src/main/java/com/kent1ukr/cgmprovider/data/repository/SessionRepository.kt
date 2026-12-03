package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.LoginResult
import com.kent1ukr.cgmprovider.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

interface SessionRepository {
    val state: StateFlow<SessionState>

    /**
     * Called once at app start. Restores a persistent session; drops one that was not meant to
     * outlive the previous run ("Remember me" unticked) or that has expired.
     */
    suspend fun restore()

    /** Stores the signed-in user and token. [persistent] = "Remember me" was ticked. */
    suspend fun start(success: LoginResult.Success, persistent: Boolean)

    /** Ends a non-persistent session; a persistent one is kept. Called when the app is closed. */
    suspend fun endIfNotPersistent()

    /** Logout: deletes the session and all user data. */
    suspend fun clear()
}

/** Synchronous access to the current token for OkHttp interceptors (they run off the main thread). */
fun interface AuthTokenProvider {
    fun currentToken(): String?
}
