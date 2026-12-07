package com.kent1ukr.cgmprovider.di

import android.app.Application
import com.kent1ukr.cgm.core.data.local.CredentialsStore
import com.kent1ukr.cgm.core.data.local.dao.GlucoseDao
import com.kent1ukr.cgm.core.data.local.dao.PatientDao
import com.kent1ukr.cgm.core.data.local.entity.PatientEntity
import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.data.repository.PatientRepository
import com.kent1ukr.cgm.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.cgm.core.presentation.patients.PatientsViewModel
import com.kent1ukr.cgm.core.presentation.settings.SettingsViewModel
import com.kent1ukr.cgm.core.data.local.dao.SessionDao
import com.kent1ukr.cgm.core.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgm.core.data.remote.api.ConnectionsApi
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.cgm.core.presentation.session.SessionRenewer
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import com.kent1ukr.cgmprovider.ui.complication.ComplicationSync
import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import com.kent1ukr.cgm.core.data.local.entity.SessionEntity
import com.kent1ukr.cgm.core.data.local.entity.UserEntity
import com.kent1ukr.cgm.core.data.repository.AuthTokenProvider
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.presentation.main.MainViewModel
import kotlinx.coroutines.CoroutineScope
import com.kent1ukr.cgm.core.data.local.crypto.CredentialsCipher
import com.kent1ukr.cgm.core.data.remote.api.LoginApi
import com.kent1ukr.cgm.core.data.repository.LoginRepository
import com.kent1ukr.cgm.core.presentation.login.LoginDefaults
import com.kent1ukr.cgm.core.presentation.login.LoginViewModel
import com.kent1ukr.cgmprovider.ui.notification.AlarmDeliveryStateSource
import com.kent1ukr.cgmprovider.ui.notification.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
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
                cgmProviderApp + module {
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
        assertNotNull(koin.get<ComplicationSync>())
        assertNotNull(koin.get<GlucoseRefreshLoop>())
        assertNotNull(koin.get<SessionRenewer>())
        assertNotNull(koin.get<GlucoseUpdateScheduler>())
        assertNotNull(koin.get<AlarmDeliveryStateSource>())
    }

    @Test
    fun `session repository is also the token provider`() {
        val koin = app.koin
        assertSame(koin.get<SessionRepository>(), koin.get<AuthTokenProvider>())
    }

    private class NoOpSessionDao : SessionDao() {
        override suspend fun getSession(): SessionEntity? = null
        override suspend fun getUser(id: String): UserEntity? = null
        override suspend fun upsertUser(user: UserEntity) = Unit
        override suspend fun upsertSession(session: SessionEntity) = Unit
        override suspend fun deleteSessions() = Unit
        override suspend fun deleteUsers() = Unit
        override suspend fun deleteReadings() = Unit
        override suspend fun deletePatients() = Unit
        override suspend fun updateToken(encryptedToken: String, expiresAtEpochSeconds: Long?) = Unit
    }

    private class NoOpPatientDao : PatientDao() {
        override fun observeAll(): Flow<List<PatientEntity>> = flowOf(emptyList())
        override fun observeSelectedId(): Flow<String?> = flowOf(null)
        override suspend fun selectedId(): String? = null
        override suspend fun selectedPatient(): PatientEntity? = null
        override suspend fun setSelectedId(id: String) = Unit
        override suspend fun deletePatients() = Unit
        override suspend fun insertPatients(patients: List<PatientEntity>) = Unit
        override suspend fun deleteReadings() = Unit
        override suspend fun logbookSeenUntil(): Long? = null
        override suspend fun updateLogbookSeenUntil(patientId: String, millis: Long) = 0
        override suspend fun resetLogbookSeenUntil() = Unit
    }

    private class NoOpGlucoseDao : GlucoseDao {
        override suspend fun upsert(reading: GlucoseReadingEntity) = Unit
        override suspend fun upsertAll(readings: List<GlucoseReadingEntity>) = Unit
        override suspend fun readingsSince(patientId: String, sinceMillis: Long): List<GlucoseReadingEntity> = emptyList()
        override suspend fun latest(): GlucoseReadingEntity? = null
        override fun observeLatest(): Flow<GlucoseReadingEntity?> = flowOf(null)
        override suspend fun deleteOlderThan(cutoffMillis: Long) = Unit
    }

    @Test
    fun `singletons are shared`() {
        val koin = app.koin
        assertSame(koin.get<LoginRepository>(), koin.get<LoginRepository>())
        assertSame(koin.get<OkHttpClient>(), koin.get<OkHttpClient>())
        assertSame(koin.get<CredentialsStore>(), koin.get<CredentialsStore>())
    }
}
