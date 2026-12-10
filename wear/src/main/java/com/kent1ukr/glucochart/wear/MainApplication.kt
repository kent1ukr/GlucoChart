package com.kent1ukr.glucochart.wear

import android.app.Application
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.wear.di.wearApp
import com.kent1ukr.glucochart.core.android.sync.SessionSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        startKoin {
            // Koin's own log names every definition it creates; not needed in release builds.
            androidLogger(if (BuildConfig.DEBUG) Level.INFO else Level.NONE)
            androidContext(this@MainApplication)
            modules(wearApp)
        }

        val sessionRepository: SessionRepository = get()
        get<CoroutineScope>().launch { sessionRepository.restore() }
        get<SessionSync>().start()
    }
}
