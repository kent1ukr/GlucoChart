package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgm.core.android.di.sharedModules
import com.kent1ukr.cgm.core.android.notification.FullScreenAlarms
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgmprovider.ui.WearSurfaceUpdater
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val cgmProviderModule = module {
    single<WearSurfaceUpdater>() bind GlucoseSurfaceUpdater::class
    // Alarms on the watch are heads-up notifications only.
    single<FullScreenAlarms> { FullScreenAlarms.None }
}

val cgmProviderApp = sharedModules + cgmProviderModule
