package com.kent1ukr.cgmprovider.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.cgmprovider.data.local.CredentialsStore
import com.kent1ukr.cgmprovider.data.repository.SessionRepository
import com.kent1ukr.cgmprovider.domain.model.SessionState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MainUiState {
    /** Session not restored yet. */
    data object Loading : MainUiState
    data object SignedOut : MainUiState
    data class SignedIn(val userName: String) : MainUiState
}

class MainViewModel(
    private val sessionRepository: SessionRepository,
    private val credentialsStore: CredentialsStore,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = sessionRepository.state
        .map { it.toUiState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = sessionRepository.state.value.toUiState(),
        )

    /** Signs out and forgets everything: session, profile and remembered credentials. */
    fun logout() {
        viewModelScope.launch {
            sessionRepository.clear()
            credentialsStore.clear()
        }
    }

    private fun SessionState.toUiState(): MainUiState = when (this) {
        SessionState.Unknown -> MainUiState.Loading
        SessionState.SignedOut -> MainUiState.SignedOut
        is SessionState.SignedIn -> MainUiState.SignedIn(user.displayName)
    }
}
