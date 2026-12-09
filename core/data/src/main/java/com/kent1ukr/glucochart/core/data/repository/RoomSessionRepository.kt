package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.local.crypto.CredentialsCipher
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.entity.SessionEntity
import com.kent1ukr.glucochart.core.data.local.entity.toDomain
import com.kent1ukr.glucochart.core.data.local.entity.toEntity
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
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

    private val _signOutReason = MutableStateFlow<SignOutReason?>(null)
    override val signOutReason: StateFlow<SignOutReason?> = _signOutReason.asStateFlow()

    // Read by OkHttp on its own threads; written under [mutex].
    @Volatile
    private var token: String? = null

    @Volatile
    private var accountId: String? = null

    @Volatile
    private var region: String? = null

    private val mutex = Mutex()

    override fun currentToken(): String? = token

    override fun currentAccountId(): String? = accountId

    override fun currentRegion(): String? = region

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
            region = session.region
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
                region = success.region,
            ),
        )
        token = success.token
        region = success.region
        accountId = sha256Hex(success.user.id)
        _signOutReason.value = null
        _state.value = SessionState.SignedIn(success.user)
    }

    override suspend fun renew(success: LoginResult.Success) = mutex.withLock {
        // Signed out (or another account signed in) while the silent sign-in was running.
        val session = dao.getSession() ?: return@withLock
        if (session.userId != success.user.id) return@withLock
        dao.renewSession(success.user.toEntity(), encrypt(success.token), success.expiresAtEpochSeconds, success.region)
        token = success.token
        region = success.region
        _state.value = SessionState.SignedIn(success.user)
    }

    override suspend fun updateToken(token: String, expiresAtEpochSeconds: Long?) = mutex.withLock {
        if (dao.getSession() == null || token == this.token) return@withLock
        dao.updateToken(encrypt(token), expiresAtEpochSeconds)
        this.token = token
    }

    override suspend fun endIfNotPersistent() = mutex.withLock {
        val session = dao.getSession() ?: return@withLock
        if (!session.persistent) {
            dao.clearAll()
            signedOut()
        }
    }

    override suspend fun clear(reason: SignOutReason?) = mutex.withLock {
        dao.clearAll()
        _signOutReason.value = reason
        signedOut()
    }

    private suspend fun encrypt(value: String): String =
        withContext(Dispatchers.IO) { Base64.encode(cipher.encrypt(value.encodeToByteArray())) }

    private fun sha256Hex(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun signedOut() {
        accountId = null
        region = null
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
