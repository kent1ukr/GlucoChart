package com.kent1ukr.cgmprovider.sync

import com.kent1ukr.cgm.core.android.sync.GlucoseUpdateService
import com.kent1ukr.cgm.core.android.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.cgm.core.domain.model.GlucoseGraph
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertType
import com.kent1ukr.cgm.core.domain.alert.SignalLossCause
import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.data.repository.LogbookResult
import com.kent1ukr.cgm.core.domain.model.LogbookEntry
import com.kent1ukr.cgm.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.cgm.core.presentation.session.RenewResult
import com.kent1ukr.cgm.core.presentation.sync.GlucoseRefreshConfig
import com.kent1ukr.cgm.core.presentation.sync.AndroidClock
import com.kent1ukr.cgm.core.presentation.sync.WakeUpAlarm
import android.app.ActivityManager
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.GraphResult
import com.kent1ukr.cgm.core.data.repository.RefreshResult
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.ui.main.MainActivity
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs the real foreground service with a fake repository (no network) and a 1-second interval.
 * Timeouts are generous because emulators can take several seconds to show the activity.
 */
@RunWith(AndroidJUnit4::class)
class GlucoseUpdateServiceDeviceTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private class FakeRepository : GlucoseRepository {
        val refreshes = AtomicInteger()
        @Volatile var result: RefreshResult = RefreshResult.NoData
        override val latest = flowOf<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = null
        override suspend fun refresh(): RefreshResult { refreshes.incrementAndGet(); return result }
        override suspend fun loadGraph(): GraphResult = GraphResult.NoData
        override suspend fun storedGraph(sinceMillis: Long): GlucoseGraph? = null
    }

    private object NoLogbook : LogbookRepository {
        override suspend fun load(): LogbookResult = LogbookResult.Loaded(emptyList())
        override suspend fun checkForNewEntries(): List<LogbookEntry> = emptyList()
    }

    private object NoAlerts : GlucoseAlertSink {
        override fun alert(type: GlucoseAlertType, reading: GlucoseReading) = Unit
        override fun signalLost(cause: SignalLossCause) = Unit
        override fun signalRestored() = Unit
        override fun clearAll() = Unit
    }

    private val repo = FakeRepository()
    private val updates = AtomicInteger()
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        stopRealService()
        loadKoinModules(
            module {
                single {
                    GlucoseRefreshLoop(
                        repo,
                        NoLogbook,
                        { updates.incrementAndGet() },
                        NoAlerts,
                        GlucoseRefreshConfig(intervalMillis = 1_000, alignAfterMeasurementMillis = 1_100),
                        AndroidClock(),
                        WakeUpAlarm.None,
                    ) { RenewResult.NotNow }
                }
            }
        )
        // A foreground service may only be started while the app is visible.
        activity = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        ServiceGlucoseUpdateScheduler(context).stop()
        activity.close()
    }

    /**
     * With a stored session, SessionSync starts the real service (with the real loop) as soon as
     * the app process starts. The service takes its loop from Koin only when it's created, so it
     * must be gone before the fake loop is swapped in; otherwise the test watches the real one.
     */
    private fun stopRealService() {
        // Not signed in: it never starts, and this just times out. Waits for the foreground
        // state, not just a running service: stopping a service started with
        // startForegroundService() before it calls startForeground() crashes the app.
        waitUntil(5_000) { serviceRunningInForeground() }
        ServiceGlucoseUpdateScheduler(context).stop()
        assertTrue("real service stopped", waitUntil(10_000) { !serviceRunning() })
    }

    @Suppress("DEPRECATION") // still returns the caller's own services
    private fun serviceRunning(): Boolean =
        context.getSystemService(ActivityManager::class.java).getRunningServices(50)
            .any { it.service.className == GlucoseUpdateService::class.java.name }

    private fun serviceRunningInForeground(): Boolean {
        @Suppress("DEPRECATION") // still returns the caller's own services
        return context.getSystemService(ActivityManager::class.java).getRunningServices(50)
            .any { it.service.className == GlucoseUpdateService::class.java.name && it.foreground }
    }

    private fun waitUntil(timeoutMillis: Long, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMillis
        while (System.currentTimeMillis() < end) {
            if (condition()) return true
            Thread.sleep(50)
        }
        return condition()
    }

    @Test
    fun runsInForegroundAndFetchesEveryInterval() {
        assertTrue(ServiceGlucoseUpdateScheduler(context).start())

        assertTrue("service in foreground", waitUntil(20_000) { serviceRunningInForeground() })
        assertTrue("3 fetches", waitUntil(20_000) { repo.refreshes.get() >= 3 })
        assertTrue("complication updated", updates.get() >= 3)
    }

    @Test
    fun stopsItselfAfterSignOut() {
        assertTrue(ServiceGlucoseUpdateScheduler(context).start())
        assertTrue(waitUntil(20_000) { repo.refreshes.get() >= 1 })

        repo.result = RefreshResult.NotSignedIn

        assertTrue("service stopped", waitUntil(20_000) { !serviceRunningInForeground() })
        val count = repo.refreshes.get()
        Thread.sleep(2_000)
        assertFalse("no more fetches", repo.refreshes.get() > count)
    }
}
