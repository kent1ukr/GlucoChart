package com.kent1ukr.glucochart.core.testing

import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSessionRepository(initial: SessionState = SessionState.SignedOut) : SessionRepository {
    override val state = MutableStateFlow(initial)
    override val signOutReason = MutableStateFlow<SignOutReason?>(null)
    var started: Pair<LoginResult.Success, Boolean>? = null
    var failOnStart = false
    var cleared = false

    override suspend fun restore() = Unit
    override suspend fun start(success: LoginResult.Success, persistent: Boolean) {
        if (failOnStart) throw IllegalStateException("disk full")
        started = success to persistent
        signOutReason.value = null
        state.value = SessionState.SignedIn(success.user)
    }
    var renewed: LoginResult.Success? = null
    override suspend fun renew(success: LoginResult.Success) {
        renewed = success
        state.value = SessionState.SignedIn(success.user)
    }
    var updatedToken: String? = null
    override suspend fun updateToken(token: String, expiresAtEpochSeconds: Long?) { updatedToken = token }
    override suspend fun endIfNotPersistent() = Unit
    override suspend fun clear(reason: SignOutReason?) {
        cleared = true
        signOutReason.value = reason
        state.value = SessionState.SignedOut
    }
}

fun testUser(firstName: String? = "Anna", email: String? = "anna@example.com") = User(
    id = "user-1", firstName = firstName, lastName = "Smith", email = email, country = "NL",
    uiLanguage = "en-US", uom = "1", dateFormat = "2", timeFormat = "2", accountType = "pat",
    createdAt = 1, lastLoginAt = 2,
)
