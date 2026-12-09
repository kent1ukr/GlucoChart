package com.kent1ukr.glucochart.phone.di

import android.app.Application
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.android.sync.SessionSync
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.repository.AuthTokenProvider
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.core.presentation.login.LoginViewModel
import com.kent1ukr.glucochart.core.presentation.main.MainViewModel
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.glucochart.core.testing.NoOpGlucoseDao
import com.kent1ukr.glucochart.core.testing.NoOpPatientDao
import com.kent1ukr.glucochart.core.testing.NoOpSessionDao
import com.kent1ukr.glucochart.phone.alarm.PhoneFullScreenAlarms
import com.kent1ukr.glucochart.phone.settings.NightModeApplier
import com.kent1ukr.glucochart.phone.settings.ThemeSettings
import com.kent1ukr.glucochart.phone.settings.ThemeViewModel
import com.kent1ukr.glucochart.phone.ui.PhoneSurfaceUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Resolves the phone app's graph; definitions the Koin plugin skipped would throw here. */
@OptIn(ExperimentalCoroutinesApi::class)
class PhoneKoinGraphTest {

    private lateinit var app: KoinApplication

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        app = koinApplication {
            androidContext(object : Application() {})
            modules(
                phoneApp + module {
                    single<SessionDao> { NoOpSessionDao() }
                    single<GlucoseDao> { NoOpGlucoseDao() }
                    single<PatientDao> { NoOpPatientDao() }
                }
            )
        }
    }

    @After
    fun tearDown() {
        app.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `all definitions resolve`() {
        val koin = app.koin
        assertTrue(koin.get<GlucoseSurfaceUpdater>() is PhoneSurfaceUpdater)
        assertTrue(koin.get<FullScreenAlarms>() is PhoneFullScreenAlarms)
        assertNotNull(koin.get<NotificationHelper>())
        assertNotNull(koin.get<ThemeSettings>())
        assertNotNull(koin.get<NightModeApplier>())
        assertNotNull(koin.get<ThemeViewModel>())
        assertNotNull(koin.get<LoginViewModel>())
        assertNotNull(koin.get<MainViewModel>())
        assertNotNull(koin.get<GlucoseRefreshLoop>())
        assertNotNull(koin.get<SessionSync>())
        assertNotNull(koin.get<GlucoseUpdateScheduler>())
        assertNotNull(koin.get<AlarmDeliveryStateSource>())
    }

    @Test
    fun `theme settings are a single instance`() {
        // DataStore allows one instance per file.
        assertSame(app.koin.get<ThemeSettings>(), app.koin.get<ThemeSettings>())
        assertSame(app.koin.get<SessionRepository>(), app.koin.get<AuthTokenProvider>())
    }
}
