package com.kent1ukr.glucochart.phone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * isSystemInDarkTheme() reads the app's configuration, which already reflects the user's choice
 * (applied with UiModeManager.setApplicationNightMode), so Light/Dark/System need nothing else.
 */
@Composable
fun GlucoChartTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
