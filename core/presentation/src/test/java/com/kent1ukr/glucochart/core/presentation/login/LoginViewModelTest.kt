package com.kent1ukr.glucochart.core.presentation.login

import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private class FakeStore(var saved: Credentials? = null) : CredentialsStore {
        override suspend fun load() = saved
        override suspend fun save(credentials: Credentials) { saved = credentials }
        override suspend fun clear() { saved = null }
    }

    private class FakeRepository(var result: LoginResult) : LoginRepository {
        var lastCredentials: Credentials? = null
        override suspend fun login(credentials: Credentials): LoginResult {
            lastCredentials = credentials
            return result
        }
    }

    private val success = LoginResult.Success(user = testUser(), token = "tok", expiresAtEpochSeconds = 0)
    private val debugDefaults = LoginDefaults("debug@example.com", "debug-pass")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        store: CredentialsStore = FakeStore(),
        repository: LoginRepository = FakeRepository(success),
        defaults: LoginDefaults = debugDefaults,
        session: FakeSessionRepository = FakeSessionRepository(),
    ) = LoginViewModel(repository, session, store, defaults)

    @Test
    fun `explains why the app signed out`() {
        val reasons = mapOf(
            SignOutReason.SESSION_EXPIRED to LoginError.SessionExpired,
            SignOutReason.PASSWORD_CHANGED to LoginError.PasswordChanged,
            SignOutReason.TERMS_NOT_ACCEPTED to LoginError.TermsNotAccepted,
            SignOutReason.APP_VERSION_TOO_OLD to LoginError.AppVersionTooOld,
        )
        for ((reason, error) in reasons) {
            val session = FakeSessionRepository().apply { signOutReason.value = reason }
            assertEquals(error, viewModel(session = session).uiState.value.error)
        }
        assertNull(viewModel().uiState.value.error)
    }

    @Test
    fun `after a rejected stored password only the email is prefilled`() {
        val state = viewModel(store = FakeStore(Credentials("saved@example.com", ""))).uiState.value
        assertEquals("saved@example.com", state.email)
        assertEquals("", state.password)
    }

    @Test
    fun `prefills debug defaults when nothing is saved`() {
        val state = viewModel().uiState.value
        assertEquals("debug@example.com", state.email)
        assertEquals("debug-pass", state.password)
    }

    @Test
    fun `remember me is checked by default`() {
        assertTrue(viewModel().uiState.value.rememberMe)
        assertTrue(viewModel(defaults = LoginDefaults("", "")).uiState.value.rememberMe)
    }

    @Test
    fun `empty defaults leave the fields empty`() {
        val state = viewModel(defaults = LoginDefaults("", "")).uiState.value
        assertEquals("", state.email)
        assertEquals("", state.password)
        assertFalse(state.canSubmit)
    }

    @Test
    fun `saved credentials win over defaults and tick remember me`() {
        val state = viewModel(store = FakeStore(Credentials("saved@example.com", "saved-pass"))).uiState.value
        assertEquals("saved@example.com", state.email)
        assertEquals("saved-pass", state.password)
        assertTrue(state.rememberMe)
    }

    @Test
    fun `successful sign-in with remember me saves credentials`() = runTest {
        val store = FakeStore()
        val vm = viewModel(store = store)
        vm.onEmailChange("  me@example.com ")
        vm.onPasswordChange("pw")
        vm.onRememberMeChange(true)
        vm.signIn()

        assertTrue(vm.uiState.value.isSignedIn)
        assertEquals(Credentials("me@example.com", "pw"), store.saved)
    }

    @Test
    fun `checkbox value at submit decides whether the session is persistent`() = runTest {
        val remembered = FakeSessionRepository()
        viewModel(session = remembered).apply { onRememberMeChange(true); signIn() }
        assertEquals(success to true, remembered.started)

        val ephemeral = FakeSessionRepository()
        viewModel(session = ephemeral).apply { onRememberMeChange(false); signIn() }
        assertEquals(success to false, ephemeral.started)
    }

    @Test
    fun `failing to store the session reports an error and saves no credentials`() = runTest {
        val store = FakeStore()
        val session = FakeSessionRepository().apply { failOnStart = true }
        val vm = viewModel(store = store, session = session)
        vm.signIn()

        assertEquals(LoginError.Unexpected, vm.uiState.value.error)
        assertFalse(vm.uiState.value.isSignedIn)
        assertNull(store.saved)
    }

    @Test
    fun `successful sign-in without remember me clears saved credentials`() = runTest {
        val store = FakeStore(Credentials("old@example.com", "old"))
        val vm = viewModel(store = store)
        vm.onRememberMeChange(false)
        vm.signIn()

        assertTrue(vm.uiState.value.isSignedIn)
        assertNull(store.saved)
    }

    @Test
    fun `rejected sign-in shows an error and saves nothing`() = runTest {
        val store = FakeStore()
        val session = FakeSessionRepository()
        val vm = viewModel(store = store, repository = FakeRepository(LoginResult.Rejected(2)), session = session)
        vm.onRememberMeChange(true)
        vm.signIn()

        val state = vm.uiState.value
        assertEquals(LoginError.Rejected(2), state.error)
        assertFalse(state.isSignedIn)
        assertFalse(state.isLoading)
        assertNull(store.saved)
        assertNull(session.started)
    }

    @Test
    fun `region redirect and network errors are reported`() = runTest {
        val repo = FakeRepository(LoginResult.RegionRedirect("eu"))
        val vm = viewModel(repository = repo)
        vm.signIn()
        assertEquals(LoginError.WrongRegion("eu"), vm.uiState.value.error)

        repo.result = LoginResult.NetworkError
        vm.signIn()
        assertEquals(LoginError.Network, vm.uiState.value.error)
    }

    @Test
    fun `an outdated app version is reported and nothing is stored`() = runTest {
        val store = FakeStore()
        val session = FakeSessionRepository()
        val vm = viewModel(store = store, repository = FakeRepository(LoginResult.AppVersionTooOld(null)), session = session)
        vm.signIn()
        assertEquals(LoginError.AppVersionTooOld, vm.uiState.value.error)
        assertNull(store.saved)
        assertNull(session.started)
    }

    @Test
    fun `terms to accept are reported and nothing is stored`() = runTest {
        val store = FakeStore()
        val session = FakeSessionRepository()
        val vm = viewModel(store = store, repository = FakeRepository(LoginResult.TermsNotAccepted("tou")), session = session)
        vm.signIn()
        assertEquals(LoginError.TermsNotAccepted, vm.uiState.value.error)
        assertNull(store.saved)
        assertNull(session.started)
    }

    @Test
    fun `editing a field clears the error`() = runTest {
        val vm = viewModel(repository = FakeRepository(LoginResult.NetworkError))
        vm.signIn()
        vm.onPasswordChange("new")
        assertNull(vm.uiState.value.error)
    }
}
