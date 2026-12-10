package com.kent1ukr.glucochart.core.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.presentation.session.SignOut
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class SettingsViewModel(
    private val signOut: SignOut,
    patientRepository: PatientRepository,
) : ViewModel() {

    /** Null until the patient list has been fetched once. */
    val patientName: StateFlow<String?> = patientRepository.selected
        .map { it?.displayName }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Signs out and forgets everything: session, profile, patients and remembered credentials. */
    fun signOut() = signOut.invoke()
}
