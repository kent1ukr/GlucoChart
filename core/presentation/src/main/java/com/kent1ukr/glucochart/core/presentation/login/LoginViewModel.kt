package com.kent1ukr.glucochart.core.presentation.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val rememberMe: Boolean = true,
    val isLoading: Boolean = false,
    val error: LoginError? = null,
    val isSignedIn: Boolean = false,
) {
    val canSubmit: Boolean get() = email.isNotBlank() && password.isNotEmpty() && !isLoading
}

sealed interface LoginError {
    data class WrongRegion(val region: String) : LoginError
    data class Rejected(val status: Int?) : LoginError
    /** New terms must be accepted in the LibreLinkUp app first. */
    data object TermsNotAccepted : LoginError
    data object AppVersionTooOld : LoginError
    /** The app signed out because the session stopped working. */
    data object SessionExpired : LoginError
    /** Signing in again with the stored password was rejected. */
    data object PasswordChanged : LoginError
    data object Network : LoginError
    data object Unexpected : LoginError
}

class LoginViewModel(
    private val loginRepository: LoginRepository,
    private val sessionRepository: SessionRepository,
    private val credentialsStore: CredentialsStore,
    private val loginDefaults: LoginDefaults,
) : ViewModel() {

    // Why the app signed out by itself, shown until the user starts typing or signs in.
    private val _uiState = MutableStateFlow(LoginUiState(error = sessionRepository.signOutReason.value?.toLoginError()))
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { prefill() }
    }

    /** Saved credentials win over the debug defaults; fields the user already typed into are kept. */
    private suspend fun prefill() {
        val saved = credentialsStore.load()
        _uiState.update { state ->
            when {
                state.email.isNotEmpty() || state.password.isNotEmpty() -> state
                saved != null -> state.copy(email = saved.email, password = saved.password)
                else -> state.copy(email = loginDefaults.email, password = loginDefaults.password)
            }
        }
    }

    fun onEmailChange(email: String) = _uiState.update { it.copy(email = email, error = null) }

    fun onPasswordChange(password: String) = _uiState.update { it.copy(password = password, error = null) }

    fun onRememberMeChange(rememberMe: Boolean) = _uiState.update { it.copy(rememberMe = rememberMe) }

    fun signIn() {
        val state = _uiState.value
        if (!state.canSubmit) return
        _uiState.update { it.copy(isLoading = true, error = null) }

        val credentials = Credentials(email = state.email.trim(), password = state.password)
        // The checkbox value at the moment the request starts decides what is kept.
        val remember = state.rememberMe
        viewModelScope.launch {
            when (val result = loginRepository.login(credentials)) {
                is LoginResult.Success -> {
                    try {
                        sessionRepository.start(result, persistent = remember)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Could not store the session", e)
                        fail(LoginError.Unexpected)
                        return@launch
                    }
                    // Only credentials that actually worked are stored.
                    persistChoice(credentials, remember)
                    _uiState.update { it.copy(isLoading = false, isSignedIn = true) }
                }
                is LoginResult.RegionRedirect -> fail(LoginError.WrongRegion(result.region))
                is LoginResult.TermsNotAccepted -> fail(LoginError.TermsNotAccepted)
                is LoginResult.AppVersionTooOld -> fail(LoginError.AppVersionTooOld)
                is LoginResult.Rejected -> fail(LoginError.Rejected(result.status))
                LoginResult.NetworkError -> fail(LoginError.Network)
            }
        }
    }

    private suspend fun persistChoice(credentials: Credentials, remember: Boolean) {
        try {
            if (remember) credentialsStore.save(credentials) else credentialsStore.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Signing in still worked; the user will just have to type the credentials next time.
            Log.e(TAG, "Could not update saved credentials", e)
        }
    }

    private fun SignOutReason.toLoginError(): LoginError = when (this) {
        SignOutReason.SESSION_EXPIRED -> LoginError.SessionExpired
        SignOutReason.PASSWORD_CHANGED -> LoginError.PasswordChanged
        SignOutReason.TERMS_NOT_ACCEPTED -> LoginError.TermsNotAccepted
        SignOutReason.APP_VERSION_TOO_OLD -> LoginError.AppVersionTooOld
    }

    private fun fail(error: LoginError) = _uiState.update { it.copy(isLoading = false, error = error) }

    private companion object {
        const val TAG = "LoginViewModel"
    }
}
