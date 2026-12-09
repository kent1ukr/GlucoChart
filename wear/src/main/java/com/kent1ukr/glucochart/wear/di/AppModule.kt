package com.kent1ukr.glucochart.wear.di

import com.kent1ukr.glucochart.core.android.di.sharedModules
import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.wear.ui.WearSurfaceUpdater
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val wearModule = module {
    single<WearSurfaceUpdater>() bind GlucoseSurfaceUpdater::class
    // Alarms on the watch are heads-up notifications only.
    single<FullScreenAlarms> { FullScreenAlarms.None }
}

val wearApp = sharedModules + wearModule
