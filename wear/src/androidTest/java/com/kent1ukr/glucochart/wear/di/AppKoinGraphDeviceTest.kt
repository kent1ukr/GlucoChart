package com.kent1ukr.glucochart.wear.di

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kent1ukr.glucochart.core.data.local.dao.SessionDao
import com.kent1ukr.glucochart.core.data.local.db.GlucoChartDatabase
import com.kent1ukr.glucochart.core.data.repository.AuthTokenProvider
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.mp.KoinPlatform

/** The app's real Koin graph (started by MainApplication), including Room. */
@RunWith(AndroidJUnit4::class)
class AppKoinGraphDeviceTest {

    private val koin = KoinPlatform.getKoin()

    @Test
    fun storageAndNetworkResolve() {
        assertNotNull(koin.get<GlucoChartDatabase>())
        assertNotNull(koin.get<SessionDao>())
        assertNotNull(koin.get<OkHttpClient>())
        assertSame(koin.get<SessionRepository>(), koin.get<AuthTokenProvider>())
    }
}
