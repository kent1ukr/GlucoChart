package com.kent1ukr.glucochart.core.android.di

import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.AndroidAlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.core.android.sync.AlarmManagerWakeUpAlarm
import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.android.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.android.sync.SessionSync
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.presentation.di.coreModules
import com.kent1ukr.glucochart.core.presentation.sync.WakeUpAlarm
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
// Each app adds its own GlucoseSurfaceUpdater (complications and tiles, or widgets) and its
// FullScreenAlarms (FullScreenAlarms.None where no alarm takes over the screen).
val androidCoreModule = module {
    single<NotificationHelper>() bind GlucoseAlertSink::class
    single<SessionSync>()
    single<ServiceGlucoseUpdateScheduler>() bind GlucoseUpdateScheduler::class
    single<AndroidAlarmDeliveryStateSource>() bind AlarmDeliveryStateSource::class
    single<AlarmManagerWakeUpAlarm>() bind WakeUpAlarm::class
}

val sharedModules = coreModules + androidCoreModule
