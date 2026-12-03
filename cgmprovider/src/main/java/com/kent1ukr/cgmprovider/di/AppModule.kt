package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgmprovider.data.local.PreferencesStore
import com.kent1ukr.cgmprovider.data.repository.LoginRepository
import com.kent1ukr.cgmprovider.data.repository.LoginRepositoryImpl
import com.kent1ukr.cgmprovider.ui.main.MainViewModel
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import com.kent1ukr.cgmprovider.util.coroutines.ApplicationSchedulerProvider
import com.kent1ukr.cgmprovider.util.coroutines.SchedulerProvider
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

// Koin compiler-plugin style: the plugin generates constructor calls for single<T>() / viewModel<T>().
// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
val cgmProviderModule = module {
    viewModel<MainViewModel>()
    single<PreferencesStore>()
    single<NotificationHelper>()
    single<LoginRepositoryImpl>() bind LoginRepository::class
}

val coroutinesModule = module {
    single<ApplicationSchedulerProvider>() bind SchedulerProvider::class
}

val cgmProviderApp = listOf(cgmProviderModule, coroutinesModule, networkModule)
