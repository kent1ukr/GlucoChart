package com.kent1ukr.cgmprovider.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Navigation 3 keys. @Serializable lets the back stack survive process death.
@Serializable
data object MainRoute : NavKey

@Serializable
data object LoginRoute : NavKey
