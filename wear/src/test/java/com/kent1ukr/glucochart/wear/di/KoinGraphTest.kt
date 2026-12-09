package com.kent1ukr.glucochart.wear.di

import android.app.Application
import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.local.dao.GlucoseDao
import com.kent1ukr.glucochart.core.data.local.dao.PatientDao
import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.glucochart.core.presentation.patients.PatientsViewModel
import com.kent1ukr.glucochart.core.presentation.settings.SettingsViewModel
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.remote.api.ConnectionsApi
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.glucochart.core.presentation.session.SessionRenewer
import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.android.sync.SessionSync
import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.core.data.repository.AuthTokenProvider
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.presentation.main.MainViewModel
import kotlinx.coroutines.CoroutineScope
import com.kent1ukr.glucochart.core.data.local.crypto.CredentialsCipher
import com.kent1ukr.glucochart.core.data.remote.api.LoginApi
import com.kent1ukr.glucochart.core.data.repository.LoginRepository
import com.kent1ukr.glucochart.core.presentation.login.LoginDefaults
import com.kent1ukr.glucochart.core.presentation.login.LoginViewModel
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import com.kent1ukr.glucochart.core.testing.NoOpGlucoseDao
import com.kent1ukr.glucochart.core.testing.NoOpPatientDao
import com.kent1ukr.glucochart.core.testing.NoOpSessionDao
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.koin.android.ext.koin.androidContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/**
 * Resolves every definition in the real graph. With the compiler-plugin DSL, a definition the
 * plugin didn't process compiles fine but throws at runtime, so this test catches that too.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KoinGraphTest {

    private lateinit var app: KoinApplication

    @Before
    fun setUp() {
        // LoginViewModel launches its prefill on Main; a never-advanced dispatcher keeps it idle.
        Dispatchers.setMain(StandardTestDispatcher())
        app = koinApplication {
            androidContext(object : Application() {})
            // Room can't open a database on the JVM; the real graph incl. Room is checked on device
            // by AppKoinGraphDeviceTest. Later definitions override earlier ones.
            modules(
                wearApp + module {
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
        assertNotNull(koin.get<OkHttpClient>())
        assertNotNull(koin.get<LoginApi>())
        assertNotNull(koin.get<LoginRepository>())
        assertNotNull(koin.get<CredentialsCipher>())
        assertNotNull(koin.get<CredentialsStore>())
        assertNotNull(koin.get<LoginDefaults>())
        assertNotNull(koin.get<NotificationHelper>())
        assertSame(koin.get<NotificationHelper>(), koin.get<GlucoseAlertSink>())
        assertNotNull(koin.get<LoginViewModel>())
        assertNotNull(koin.get<MainViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<PatientsViewModel>())
        assertNotNull(koin.get<PatientRepository>())
        assertNotNull(koin.get<LogbookRepository>())
        assertNotNull(koin.get<LogbookViewModel>())
        assertNotNull(koin.get<CoroutineScope>())
        assertNotNull(koin.get<ConnectionsApi>())
        assertNotNull(koin.get<GlucoseRepository>())
        assertNotNull(koin.get<GlucoseSurfaceUpdater>())
        assertNotNull(koin.get<SessionSync>())
        assertNotNull(koin.get<GlucoseRefreshLoop>())
        assertNotNull(koin.get<SessionRenewer>())
        assertNotNull(koin.get<GlucoseUpdateScheduler>())
        assertNotNull(koin.get<AlarmDeliveryStateSource>())
        assertSame(FullScreenAlarms.None, koin.get<FullScreenAlarms>())
    }

    @Test
    fun `session repository is also the token provider`() {
        val koin = app.koin
        assertSame(koin.get<SessionRepository>(), koin.get<AuthTokenProvider>())
    }

    @Test
    fun `singletons are shared`() {
        val koin = app.koin
        assertSame(koin.get<LoginRepository>(), koin.get<LoginRepository>())
        assertSame(koin.get<OkHttpClient>(), koin.get<OkHttpClient>())
        assertSame(koin.get<CredentialsStore>(), koin.get<CredentialsStore>())
    }
}
