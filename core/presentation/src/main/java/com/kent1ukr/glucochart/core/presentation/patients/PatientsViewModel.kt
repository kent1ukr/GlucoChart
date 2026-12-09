package com.kent1ukr.glucochart.core.presentation.patients

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PatientsUiState(
    val patients: List<Patient> = emptyList(),
    val selectedId: String? = null,
    val status: LoadStatus = LoadStatus.LOADING,
)

enum class LoadStatus { LOADING, LOADED, FAILED }

class PatientsViewModel(
    private val patientRepository: PatientRepository,
    private val glucoseRepository: GlucoseRepository,
    private val surfaceUpdater: GlucoseSurfaceUpdater,
    private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val status = MutableStateFlow(LoadStatus.LOADING)

    // The cached list is shown at once; the fetch only updates it.
    val uiState: StateFlow<PatientsUiState> = combine(
        patientRepository.patients,
        patientRepository.selectedId,
        status,
        ::PatientsUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PatientsUiState())

    init {
        viewModelScope.launch {
            status.value = if (patientRepository.refresh()) LoadStatus.LOADED else LoadStatus.FAILED
        }
    }

    fun select(id: String) {
        // The screen is closed right away, which would cancel viewModelScope mid-way.
        applicationScope.launch {
            if (!patientRepository.select(id)) return@launch
            // The previous patient's reading is gone; show the empty state until the new one arrives.
            surfaceUpdater.requestUpdateAll()
            glucoseRepository.refresh()
            surfaceUpdater.requestUpdateAll()
        }
    }
}
