package com.kent1ukr.cgmphone.di

import com.kent1ukr.cgm.core.android.di.sharedModules
import com.kent1ukr.cgm.core.android.notification.FullScreenAlarms
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgmphone.alarm.PhoneFullScreenAlarms
import com.kent1ukr.cgmphone.settings.DataStoreThemeSettings
import com.kent1ukr.cgmphone.settings.NightModeApplier
import com.kent1ukr.cgmphone.settings.ThemeSettings
import com.kent1ukr.cgmphone.settings.ThemeViewModel
import com.kent1ukr.cgmphone.settings.UiModeManagerNightModeApplier
import com.kent1ukr.cgmphone.ui.PhoneSurfaceUpdater
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

val phoneModule = module {
    single<PhoneSurfaceUpdater>() bind GlucoseSurfaceUpdater::class
    single<PhoneFullScreenAlarms>() bind FullScreenAlarms::class
    single<DataStoreThemeSettings>() bind ThemeSettings::class
    single<UiModeManagerNightModeApplier>() bind NightModeApplier::class
    viewModel<ThemeViewModel>()
}

val phoneApp = sharedModules + phoneModule
