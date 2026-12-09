package com.kent1ukr.glucochart.core.presentation.session

import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRenewerTest {

    private class FakeStore(var saved: Credentials?) : CredentialsStore {
        override suspend fun load() = saved
        override suspend fun save(credentials: Credentials) { saved = credentials }
        override suspend fun clear() { saved = null }
    }

    private class FakeLogin(var result: LoginResult) : LoginRepository {
        var calls = 0
        override suspend fun login(credentials: Credentials): LoginResult { calls++; return result }
    }

    private class FakeClock(var elapsed: Long = 0) : Clock {
        override fun elapsedMillis() = elapsed
        override fun currentTimeMillis() = elapsed
    }

    private val user = testUser()
    private val credentials = Credentials("user@example.com", "pw")
    private val success = LoginResult.Success(user = user, token = "new-token", expiresAtEpochSeconds = 1)

    private val session = FakeSessionRepository(SessionState.SignedIn(user))
    private val store = FakeStore(credentials)
    private val login = FakeLogin(success)
    private val clock = FakeClock()
    private val renewer = StoredCredentialsSessionRenewer(login, session, store, clock)

    @Test
    fun `same user gets the new token and keeps the session data`() = runTest {
        assertEquals(RenewResult.Renewed, renewer.renew())
        assertEquals(success, session.renewed)
        assertNull(session.started) // start() would wipe patients and readings
        assertFalse(session.cleared)
    }

    @Test
    fun `another account behind the stored credentials starts a fresh session`() = runTest {
        val other = success.copy(user = testUser().copy(id = "user-2"))
        login.result = other
        assertEquals(RenewResult.Renewed, renewer.renew())
        assertEquals(other to true, session.started)
    }

    @Test
    fun `without stored credentials the user is signed out`() = runTest {
        store.saved = null
        assertEquals(RenewResult.SignedOut(SignOutReason.SESSION_EXPIRED), renewer.renew())
        assertEquals(SignOutReason.SESSION_EXPIRED, session.signOutReason.value)
        assertEquals(SessionState.SignedOut, session.state.value)
        assertEquals(0, login.calls)
    }

    @Test
    fun `a stored email without password counts as no credentials`() = runTest {
        store.saved = Credentials("user@example.com", "")
        assertEquals(RenewResult.SignedOut(SignOutReason.SESSION_EXPIRED), renewer.renew())
        assertEquals(0, login.calls)
    }

    @Test
    fun `a rejected password is forgotten but the email kept`() = runTest {
        login.result = LoginResult.Rejected(2)
        assertEquals(RenewResult.SignedOut(SignOutReason.PASSWORD_CHANGED), renewer.renew())
        assertEquals(Credentials("user@example.com", ""), store.saved)
        assertTrue(session.cleared)
    }

    @Test
    fun `server trouble is not taken as a wrong password`() = runTest {
        for (status in listOf(null, 429, 500, 503)) {
            clock.elapsed += 10 * 60_000 // past the rate limit
            login.result = LoginResult.Rejected(status)
            assertEquals("status $status", RenewResult.NotNow, renewer.renew())
        }
        assertEquals(credentials, store.saved)
        assertFalse(session.cleared)
    }

    @Test
    fun `an app version LibreLinkUp no longer accepts signs out but keeps the password`() = runTest {
        login.result = LoginResult.AppVersionTooOld("4.17.0")
        assertEquals(RenewResult.SignedOut(SignOutReason.APP_VERSION_TOO_OLD), renewer.renew())
        assertEquals(credentials, store.saved)
    }

    @Test
    fun `new terms sign out but keep the password`() = runTest {
        login.result = LoginResult.TermsNotAccepted("tou")
        assertEquals(RenewResult.SignedOut(SignOutReason.TERMS_NOT_ACCEPTED), renewer.renew())
        assertEquals(credentials, store.saved)
    }

    @Test
    fun `no connection keeps the session for a later try`() = runTest {
        login.result = LoginResult.NetworkError
        assertEquals(RenewResult.NotNow, renewer.renew())
        assertFalse(session.cleared)
    }

    @Test
    fun `at most one sign-in attempt per 5 minutes`() = runTest {
        login.result = LoginResult.NetworkError
        renewer.renew()
        clock.elapsed += 4 * 60_000
        assertEquals(RenewResult.NotNow, renewer.renew())
        assertEquals(1, login.calls)
        clock.elapsed += 60_000
        renewer.renew()
        assertEquals(2, login.calls)
    }

    @Test
    fun `nothing happens when already signed out`() = runTest {
        session.state.value = SessionState.SignedOut
        assertEquals(RenewResult.NotNow, renewer.renew())
        assertEquals(0, login.calls)
    }
}
