package com.kent1ukr.cgmprovider.di

import android.app.Application
import android.content.Context
import com.kent1ukr.cgmprovider.provider.repository.LoginRepository
import com.kent1ukr.cgmprovider.provider.repository.LoginRepositoryImpl
import com.kent1ukr.cgmprovider.provider.rest.retrofitClient
import com.kent1ukr.cgmprovider.utils.coroutines.ApplicationSchedulerProvider
import com.kent1ukr.cgmprovider.utils.coroutines.SchedulerProvider
import com.kent1ukr.cgmprovider.view.main.MainViewModel
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

class PreferencesStore(private val context: Context)
class NotificationHelper(private val application: Application)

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

val cgmProviderApp = listOf(cgmProviderModule, coroutinesModule, retrofitClient)
