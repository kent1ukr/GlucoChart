package com.kent1ukr.glucochart.core.presentation.session

import android.util.Log
import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

sealed interface RenewResult {
    /** A new token is in place; the failed request can be repeated. */
    data object Renewed : RenewResult

    /** The session was ended; the UI shows [reason]. */
    data class SignedOut(val reason: SignOutReason) : RenewResult

    /** Nothing changed (no connection, server error, or tried too recently); try again later. */
    data object NotNow : RenewResult
}

/** Recovers from a rejected token (HTTP 401). */
fun interface SessionRenewer {
    suspend fun renew(): RenewResult
}

/**
 * Signs in again with the credentials stored by "Remember me". Without them, or when they no
 * longer work, the user is signed out with a reason instead of the app failing silently.
 */
class StoredCredentialsSessionRenewer(
    private val loginRepository: LoginRepository,
    private val sessionRepository: SessionRepository,
    private val credentialsStore: CredentialsStore,
    private val clock: Clock,
) : SessionRenewer {

    private val mutex = Mutex()
    private var lastAttemptElapsed: Long? = null

    override suspend fun renew(): RenewResult = mutex.withLock {
        if (sessionRepository.state.value !is SessionState.SignedIn) return@withLock RenewResult.NotNow
        val credentials = credentialsStore.load()
            ?.takeIf { it.email.isNotBlank() && it.password.isNotEmpty() }
            ?: return@withLock signOut(SignOutReason.SESSION_EXPIRED)

        // A broken account must not turn into a burst of login calls.
        val now = clock.elapsedMillis()
        val last = lastAttemptElapsed
        if (last != null && now - last < MIN_INTERVAL_MILLIS) return@withLock RenewResult.NotNow
        lastAttemptElapsed = now

        Log.i(TAG, "Token rejected; signing in again with stored credentials")
        when (val result = loginRepository.login(credentials)) {
            is LoginResult.Success -> {
                val current = (sessionRepository.state.value as? SessionState.SignedIn)?.user?.id
                when (current) {
                    // Signed out meanwhile: don't sign back in behind the user's back.
                    null -> RenewResult.NotNow
                    result.user.id -> {
                        sessionRepository.renew(result)
                        RenewResult.Renewed
                    }
                    // The stored credentials now belong to another account; start over cleanly.
                    else -> {
                        sessionRepository.start(result, persistent = true)
                        RenewResult.Renewed
                    }
                }
            }
            is LoginResult.Rejected ->
                if (result.isTemporary()) {
                    RenewResult.NotNow
                } else {
                    // Retrying a known-wrong password would look like brute force. The email
                    // stays, so the form is prefilled.
                    credentialsStore.save(credentials.copy(password = ""))
                    signOut(SignOutReason.PASSWORD_CHANGED)
                }
            // The password is still right; only the user can accept the terms.
            is LoginResult.TermsNotAccepted -> signOut(SignOutReason.TERMS_NOT_ACCEPTED)
            // Valid redirects are followed by the login itself; this one names an unusable region.
            is LoginResult.RegionRedirect -> signOut(SignOutReason.SESSION_EXPIRED)
            is LoginResult.AppVersionTooOld -> signOut(SignOutReason.APP_VERSION_TOO_OLD)
            LoginResult.NetworkError -> RenewResult.NotNow
        }
    }

    private suspend fun signOut(reason: SignOutReason): RenewResult {
        Log.i(TAG, "Signing out: $reason")
        sessionRepository.clear(reason)
        return RenewResult.SignedOut(reason)
    }

    /** Server trouble or an unreadable answer, rather than a verdict on the password. */
    private fun LoginResult.Rejected.isTemporary(): Boolean {
        val code = status ?: return true
        return code == HTTP_TOO_MANY_REQUESTS || code >= HTTP_SERVER_ERROR
    }

    private companion object {
        const val TAG = "SessionRenewer"
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_SERVER_ERROR = 500
        val MIN_INTERVAL_MILLIS = TimeUnit.MINUTES.toMillis(5)
    }
}
