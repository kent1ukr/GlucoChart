package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgm.core.presentation.di.coreModules
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.ui.complication.ComplicationSync
import com.kent1ukr.cgmprovider.ui.complication.WearComplicationUpdater
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
val cgmProviderModule = module {
    single<NotificationHelper>() bind GlucoseAlertSink::class
    single<WearComplicationUpdater>() bind GlucoseSurfaceUpdater::class
    single<ComplicationSync>()
    single<ServiceGlucoseUpdateScheduler>() bind GlucoseUpdateScheduler::class
}

val cgmProviderApp = coreModules + cgmProviderModule
