package com.kent1ukr.glucochart.phone.settings

import android.app.UiModeManager
import android.content.Context

/** Makes the whole app (activities, splash screen, widgets' context) use the chosen mode. */
fun interface NightModeApplier {
    fun apply(mode: ThemeMode)
}

/**
 * UiModeManager.setApplicationNightMode (Android 12+) is kept by the system across restarts and
 * reboots, so it only needs calling when the choice changes. It recreates visible activities.
 */
class UiModeManagerNightModeApplier(context: Context) : NightModeApplier {
    private val uiModeManager = context.getSystemService(UiModeManager::class.java)

    override fun apply(mode: ThemeMode) {
        uiModeManager.setApplicationNightMode(nightModeFor(mode))
    }

    companion object {
        fun nightModeFor(mode: ThemeMode): Int = when (mode) {
            ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
            ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
            ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
        }
    }
}
