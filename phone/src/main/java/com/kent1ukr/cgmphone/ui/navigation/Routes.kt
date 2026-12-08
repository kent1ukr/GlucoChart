package com.kent1ukr.cgmphone.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// @Serializable lets the back stack survive process death.
@Serializable
data object MainRoute : NavKey

@Serializable
data object SettingsRoute : NavKey
