package com.kent1ukr.glucochart.core.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val sessionRepository: SessionRepository,
    private val credentialsStore: CredentialsStore,
    patientRepository: PatientRepository,
    private val applicationScope: CoroutineScope,
) : ViewModel() {

    /** Null until the patient list has been fetched once. */
    val patientName: StateFlow<String?> = patientRepository.selected
        .map { it?.displayName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Signs out and forgets everything: session, profile, patients and remembered credentials. */
    fun signOut() {
        // The screen is closed right away, which would cancel viewModelScope mid-way.
        applicationScope.launch {
            sessionRepository.clear()
            credentialsStore.clear()
        }
    }
}
