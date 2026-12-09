package com.kent1ukr.glucochart.wear.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// @Serializable lets the back stack survive process death.
@Serializable
data object MainRoute : NavKey

@Serializable
data object LoginRoute : NavKey

@Serializable
data object SettingsRoute : NavKey

@Serializable
data object PatientsRoute : NavKey

@Serializable
data object LogbookRoute : NavKey
