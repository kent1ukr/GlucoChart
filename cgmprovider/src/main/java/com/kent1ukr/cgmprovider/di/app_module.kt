package com.kent1ukr.cgmprovider.di

import android.app.Application
import android.content.Context
import com.kent1ukr.cgmprovider.provider.repository.LoginRepository
import com.kent1ukr.cgmprovider.provider.repository.LoginRepositoryImpl
import com.kent1ukr.cgmprovider.provider.rest.retrofitClient
import com.kent1ukr.cgmprovider.utils.coroutines.ApplicationSchedulerProvider
import com.kent1ukr.cgmprovider.utils.coroutines.SchedulerProvider
import com.kent1ukr.cgmprovider.view.main.MainViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.plugin.module.dsl.single

class PreferencesStore(private val context: Context)
class NotificationHelper(private val application: Application)

val cgmProviderModule = module {
    // TODO: implement ViewModels
    viewModel{ MainViewModel(get(), get())}
    single<PreferencesStore>()
    single<NotificationHelper>()
    single<LoginRepository>{ LoginRepositoryImpl(get())}
}

val coroutinesModule = module {
    // provided components
    single<SchedulerProvider> { ApplicationSchedulerProvider() }
}

val cgmProviderApp = listOf(cgmProviderModule, coroutinesModule, retrofitClient)
