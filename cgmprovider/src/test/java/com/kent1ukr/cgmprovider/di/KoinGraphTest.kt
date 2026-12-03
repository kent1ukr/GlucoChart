package com.kent1ukr.cgmprovider.di

import android.app.Application
import com.kent1ukr.cgmprovider.data.local.PreferencesStore
import com.kent1ukr.cgmprovider.data.remote.api.LoginApi
import com.kent1ukr.cgmprovider.data.repository.LoginRepository
import com.kent1ukr.cgmprovider.ui.main.MainViewModel
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import com.kent1ukr.cgmprovider.util.coroutines.SchedulerProvider
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication

/**
 * Resolves every definition in the real graph. With the compiler-plugin DSL, a definition the
 * plugin didn't process compiles fine but throws at runtime, so this test catches that too.
 */
class KoinGraphTest {

    private val app: KoinApplication = koinApplication {
        androidContext(object : Application() {})
        modules(cgmProviderApp)
    }

    @After
    fun tearDown() = app.close()

    @Test
    fun `all definitions resolve`() {
        val koin = app.koin
        assertNotNull(koin.get<OkHttpClient>())
        assertNotNull(koin.get<LoginApi>())
        assertNotNull(koin.get<LoginRepository>())
        assertNotNull(koin.get<SchedulerProvider>())
        assertNotNull(koin.get<PreferencesStore>())
        assertNotNull(koin.get<NotificationHelper>())
        assertNotNull(koin.get<MainViewModel>())
    }

    @Test
    fun `singletons are shared`() {
        val koin = app.koin
        assertSame(koin.get<LoginRepository>(), koin.get<LoginRepository>())
        assertSame(koin.get<OkHttpClient>(), koin.get<OkHttpClient>())
    }
}
