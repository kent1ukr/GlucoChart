package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgm.core.presentation.di.coreModules
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.ui.complication.ComplicationSync
import com.kent1ukr.cgmprovider.ui.WearSurfaceUpdater
import com.kent1ukr.cgmprovider.ui.notification.AlarmDeliveryStateSource
import com.kent1ukr.cgmprovider.ui.notification.AndroidAlarmDeliveryStateSource
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
val cgmProviderModule = module {
    single<NotificationHelper>() bind GlucoseAlertSink::class
    single<WearSurfaceUpdater>() bind GlucoseSurfaceUpdater::class
    single<ComplicationSync>()
    single<ServiceGlucoseUpdateScheduler>() bind GlucoseUpdateScheduler::class
    single<AndroidAlarmDeliveryStateSource>() bind AlarmDeliveryStateSource::class
}

val cgmProviderApp = coreModules + cgmProviderModule
