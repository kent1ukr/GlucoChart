package com.kent1ukr.cgmprovider.di

import com.kent1ukr.cgmprovider.data.repository.LoginRepository
import com.kent1ukr.cgmprovider.data.repository.LoginRepositoryImpl
import com.kent1ukr.cgmprovider.ui.login.LoginViewModel
import com.kent1ukr.cgmprovider.ui.main.MainViewModel
import com.kent1ukr.cgmprovider.ui.login.provideLoginDefaults
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

// Koin compiler-plugin style: the plugin generates constructor calls for single<T>() / viewModel<T>().
// Interfaces are exposed with `bind`, since the plugin needs the concrete class to construct.
/** Outlives every screen; for work that must finish even when the UI is gone. */
fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

val cgmProviderModule = module {
    single { create(::provideApplicationScope) }
    viewModel<MainViewModel>()
    viewModel<LoginViewModel>()
    single<NotificationHelper>()
    single<LoginRepositoryImpl>() bind LoginRepository::class
    single { create(::provideLoginDefaults) }
}

val cgmProviderApp = listOf(cgmProviderModule, storageModule, networkModule)
