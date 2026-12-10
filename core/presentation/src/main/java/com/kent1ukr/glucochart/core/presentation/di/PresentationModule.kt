package com.kent1ukr.glucochart.core.presentation.di

import com.kent1ukr.glucochart.core.data.di.dataModules
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.glucochart.core.presentation.login.LoginViewModel
import com.kent1ukr.glucochart.core.presentation.login.provideLoginDefaults
import com.kent1ukr.glucochart.core.presentation.main.MainViewModel
import com.kent1ukr.glucochart.core.presentation.patients.PatientsViewModel
import com.kent1ukr.glucochart.core.presentation.session.AppSignOut
import com.kent1ukr.glucochart.core.presentation.session.SessionRenewer
import com.kent1ukr.glucochart.core.presentation.session.SignOut
import com.kent1ukr.glucochart.core.presentation.session.StoredCredentialsSessionRenewer
import com.kent1ukr.glucochart.core.presentation.settings.SettingsViewModel
import com.kent1ukr.glucochart.core.presentation.sync.AndroidClock
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.glucochart.core.presentation.sync.RefreshLoopStatus
import com.kent1ukr.glucochart.core.presentation.sync.provideGlucoseRefreshConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

/** Outlives every screen; for work that must finish even when the UI is gone. */
fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

// Needs a GlucoseSurfaceUpdater and a GlucoseAlertSink from the app.
val presentationModule = module {
    single { create(::provideApplicationScope) }
    viewModel<MainViewModel>()
    viewModel<LoginViewModel>()
    viewModel<SettingsViewModel>()
    viewModel<PatientsViewModel>()
    viewModel<LogbookViewModel>()
    viewModel<DisclaimerViewModel>()
    single { create(::provideGlucoseRefreshConfig) }
    single<AndroidClock>() bind Clock::class
    single<StoredCredentialsSessionRenewer>() bind SessionRenewer::class
    single<AppSignOut>() bind SignOut::class
    single<GlucoseRefreshLoop>() bind RefreshLoopStatus::class
    single { create(::provideLoginDefaults) }
}

/** Everything shared; an app adds its platform module on top. */
val coreModules = dataModules + presentationModule
