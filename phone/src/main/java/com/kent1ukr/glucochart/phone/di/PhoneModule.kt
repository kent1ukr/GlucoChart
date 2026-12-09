package com.kent1ukr.glucochart.phone.di

import com.kent1ukr.glucochart.core.android.di.sharedModules
import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.phone.alarm.PhoneFullScreenAlarms
import com.kent1ukr.glucochart.phone.settings.DataStoreThemeSettings
import com.kent1ukr.glucochart.phone.settings.NightModeApplier
import com.kent1ukr.glucochart.phone.settings.ThemeSettings
import com.kent1ukr.glucochart.phone.settings.ThemeViewModel
import com.kent1ukr.glucochart.phone.settings.UiModeManagerNightModeApplier
import com.kent1ukr.glucochart.phone.ui.PhoneSurfaceUpdater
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
