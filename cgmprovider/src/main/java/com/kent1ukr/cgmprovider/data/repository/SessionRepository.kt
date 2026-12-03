package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.LoginResult
import com.kent1ukr.cgmprovider.domain.model.SessionState
import kotlinx.coroutines.flow.StateFlow

interface SessionRepository {
    val state: StateFlow<SessionState>

    suspend fun restore()

    suspend fun start(success: LoginResult.Success, persistent: Boolean)

    suspend fun updateToken(token: String, expiresAtEpochSeconds: Long?)

    suspend fun endIfNotPersistent()

    suspend fun clear()
}

/** Synchronous access to the current token for OkHttp interceptors (they run off the main thread). */
interface AuthTokenProvider {
    fun currentToken(): String?

    fun currentAccountId(): String?
}
