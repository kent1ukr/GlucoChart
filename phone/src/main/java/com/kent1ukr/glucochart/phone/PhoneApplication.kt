package com.kent1ukr.glucochart.phone

import android.app.Application
import com.kent1ukr.glucochart.core.android.sync.SessionSync
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.phone.di.phoneApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class PhoneApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            // Koin's own log names every definition it creates; not needed in release builds.
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.NONE)
            androidContext(this@PhoneApplication)
            modules(phoneApp)
        }

        val sessionRepository: SessionRepository = get()
        get<CoroutineScope>().launch { sessionRepository.restore() }
        // Starts the minute-by-minute updates on sign-in and stops them on sign-out.
        get<SessionSync>().start()
    }
}
