package com.kent1ukr.cgmphone.ui

import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater

/** Home-screen widgets are refreshed here once they exist (E2 phase 4); until then, nothing. */
class PhoneSurfaceUpdater : GlucoseSurfaceUpdater {
    override fun requestUpdateAll() = Unit
}
