package com.kent1ukr.glucochart.core.presentation

/**
 * Tells everything outside the app that shows glucose (watch-face complications, home-screen
 * widgets) to redraw from the stored data. Each app provides its own.
 */
fun interface GlucoseSurfaceUpdater {
    fun requestUpdateAll()
}
