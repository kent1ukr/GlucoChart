package com.kent1ukr.cgmprovider.data.repository

import android.util.Log
import com.kent1ukr.cgmprovider.data.local.crypto.CredentialsCipher
import com.kent1ukr.cgmprovider.data.local.dao.SessionDao
import com.kent1ukr.cgmprovider.data.local.entity.SessionEntity
import com.kent1ukr.cgmprovider.data.local.entity.toDomain
import com.kent1ukr.cgmprovider.data.local.entity.toEntity
import com.kent1ukr.cgmprovider.domain.model.LoginResult
import com.kent1ukr.cgmprovider.domain.model.SessionState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import kotlin.io.encoding.Base64

class RoomSessionRepository(
    private val dao: SessionDao,
    private val cipher: CredentialsCipher,
) : SessionRepository, AuthTokenProvider {

    private val _state = MutableStateFlow<SessionState>(SessionState.Unknown)
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    // Read by OkHttp on its own threads; written under [mutex].
    @Volatile
    private var token: String? = null

    @Volatile
    private var accountId: String? = null

    private val mutex = Mutex()

    override fun currentToken(): String? = token

    override fun currentAccountId(): String? = accountId

    override suspend fun restore() = mutex.withLock {
        val session = dao.getSession()
        val user = session?.let { dao.getUser(it.userId) }
        val restoredToken = when {
            session == null || user == null -> null
            !session.persistent -> null.also { Log.i(TAG, "Dropping session that wasn't remembered") }
            session.isExpired() -> null.also { Log.i(TAG, "Dropping expired session") }
            else -> decryptOrNull(session.encryptedToken)
        }
        if (restoredToken == null || user == null) {
            if (session != null || user != null) dao.clearAll()
            signedOut()
        } else {
            token = restoredToken
            accountId = sha256Hex(user.id)
            _state.value = SessionState.SignedIn(user.toDomain())
        }
    }

    override suspend fun start(success: LoginResult.Success, persistent: Boolean) = mutex.withLock {
        val encrypted = encrypt(success.token)
        dao.replaceSession(
            user = success.user.toEntity(),
            session = SessionEntity(
                userId = success.user.id,
                encryptedToken = encrypted,
                expiresAtEpochSeconds = success.expiresAtEpochSeconds,
                persistent = persistent,
            ),
        )
        token = success.token
        accountId = sha256Hex(success.user.id)
        _state.value = SessionState.SignedIn(success.user)
    }

    override suspend fun updateToken(token: String, expiresAtEpochSeconds: Long?) = mutex.withLock {
        val session = dao.getSession() ?: return@withLock
        if (token == this.token) return@withLock
        dao.upsertSession(
            session.copy(encryptedToken = encrypt(token), expiresAtEpochSeconds = expiresAtEpochSeconds),
        )
        this.token = token
    }

    override suspend fun endIfNotPersistent() = mutex.withLock {
        val session = dao.getSession() ?: return@withLock
        if (!session.persistent) {
            dao.clearAll()
            signedOut()
        }
    }

    override suspend fun clear() = mutex.withLock {
        dao.clearAll()
        signedOut()
    }

    private suspend fun encrypt(value: String): String =
        withContext(Dispatchers.IO) { Base64.encode(cipher.encrypt(value.encodeToByteArray())) }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun signedOut() {
        accountId = null
        token = null
        _state.value = SessionState.SignedOut
    }

    private suspend fun decryptOrNull(encrypted: String): String? = try {
        withContext(Dispatchers.IO) { cipher.decrypt(Base64.decode(encrypted)).decodeToString() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Stored token could not be decrypted", e)
        null
    }

    private fun SessionEntity.isExpired(): Boolean =
        expiresAtEpochSeconds != null && expiresAtEpochSeconds * 1000 <= System.currentTimeMillis()

    private companion object {
        const val TAG = "SessionRepository"
    }
}
