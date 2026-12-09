package com.kent1ukr.glucochart.phone.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(
    private val settings: ThemeSettings,
    private val nightMode: NightModeApplier,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    fun select(mode: ThemeMode) {
        viewModelScope.launch {
            settings.setThemeMode(mode)
            nightMode.apply(mode)
        }
    }
}
