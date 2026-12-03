package com.kent1ukr.cgmprovider

import android.app.Application
import com.kent1ukr.cgmprovider.data.repository.SessionRepository
import com.kent1ukr.cgmprovider.di.cgmProviderApp
import com.kent1ukr.cgmprovider.ui.complication.ComplicationSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidLogger()
            androidContext(this@MainApplication)
            modules(cgmProviderApp)
        }

        // Restore a remembered session, or wipe one left over from a run without "Remember me".
        val sessionRepository: SessionRepository = get()
        get<CoroutineScope>().launch { sessionRepository.restore() }
        get<ComplicationSync>().start()
    }
}
