package com.kent1ukr.cgmprovider.ui.login

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.cgmprovider.data.local.CredentialsStore
import com.kent1ukr.cgmprovider.data.repository.LoginRepository
import com.kent1ukr.cgmprovider.domain.model.Credentials
import com.kent1ukr.cgmprovider.domain.model.LoginResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val rememberMe: Boolean = false,
    val isLoading: Boolean = false,
    val error: LoginError? = null,
    val isSignedIn: Boolean = false,
) {
    val canSubmit: Boolean get() = email.isNotBlank() && password.isNotEmpty() && !isLoading
}

sealed interface LoginError {
    data class WrongRegion(val region: String) : LoginError
    data class Rejected(val status: Int?) : LoginError
    data object Network : LoginError
}

class LoginViewModel(
    private val loginRepository: LoginRepository,
    private val credentialsStore: CredentialsStore,
    private val loginDefaults: LoginDefaults,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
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
                saved != null -> state.copy(email = saved.email, password = saved.password, rememberMe = true)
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
        viewModelScope.launch {
            when (val result = loginRepository.login(credentials)) {
                is LoginResult.Success -> {
                    // Only credentials that actually worked are stored.
                    persistChoice(credentials, remember = state.rememberMe)
                    _uiState.update { it.copy(isLoading = false, isSignedIn = true) }
                }
                is LoginResult.RegionRedirect -> fail(LoginError.WrongRegion(result.region))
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

    private fun fail(error: LoginError) = _uiState.update { it.copy(isLoading = false, error = error) }

    private companion object {
        const val TAG = "LoginViewModel"
    }
}
