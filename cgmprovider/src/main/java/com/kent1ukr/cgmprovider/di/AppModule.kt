package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgmprovider.data.repository.LoginRepository
import com.kent1ukr.cgmprovider.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgmprovider.data.repository.LoginRepositoryImpl
import com.kent1ukr.cgmprovider.sync.AndroidClock
import com.kent1ukr.cgmprovider.sync.Clock
import com.kent1ukr.cgmprovider.sync.GlucoseRefreshLoop
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.sync.provideGlucoseRefreshConfig
import com.kent1ukr.cgmprovider.ui.complication.ComplicationSync
import com.kent1ukr.cgmprovider.ui.complication.ComplicationUpdater
import com.kent1ukr.cgmprovider.ui.complication.WearComplicationUpdater
import com.kent1ukr.cgmprovider.ui.login.LoginViewModel
import com.kent1ukr.cgmprovider.ui.main.MainViewModel
import com.kent1ukr.cgmprovider.ui.login.provideLoginDefaults
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import com.kent1ukr.cgmprovider.ui.patients.PatientsViewModel
import com.kent1ukr.cgmprovider.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
/** Outlives every screen; for work that must finish even when the UI is gone. */
fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

val cgmProviderModule = module {
    single { create(::provideApplicationScope) }
    viewModel<MainViewModel>()
    viewModel<LoginViewModel>()
    viewModel<SettingsViewModel>()
    viewModel<PatientsViewModel>()
    single<NotificationHelper>() bind GlucoseAlertSink::class
    single<WearComplicationUpdater>() bind ComplicationUpdater::class
    single<ComplicationSync>()
    single { create(::provideGlucoseRefreshConfig) }
    single<AndroidClock>() bind Clock::class
    single<GlucoseRefreshLoop>()
    single<ServiceGlucoseUpdateScheduler>() bind GlucoseUpdateScheduler::class
    single<LoginRepositoryImpl>() bind LoginRepository::class
    single { create(::provideLoginDefaults) }
}

val cgmProviderApp = listOf(cgmProviderModule, storageModule, networkModule)
