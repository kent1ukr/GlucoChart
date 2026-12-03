package com.kent1ukr.cgmprovider

import android.app.Application
import com.kent1ukr.cgmprovider.di.cgmProviderApp
import com.kent1ukr.cgmprovider.di.localAndroidDatasourceModule
//import com.kent1ukr.cgmprovider.di.remoteDatasourceModule
import com.kent1ukr.cgmprovider.provider.rest.retrofitClient
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@MainApplication)
            modules(cgmProviderApp + localAndroidDatasourceModule)
        }
    }
}


