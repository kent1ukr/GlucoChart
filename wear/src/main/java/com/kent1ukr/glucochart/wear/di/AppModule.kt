package com.kent1ukr.glucochart.wear.di

import com.kent1ukr.glucochart.core.android.di.sharedModules
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.wear.ui.WearSurfaceUpdater
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

val wearModule = module {
    single<WearSurfaceUpdater>() bind GlucoseSurfaceUpdater::class
}

val wearApp = sharedModules + wearModule
