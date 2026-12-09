package com.kent1ukr.glucochart.wear.sync

import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateService
import com.kent1ukr.glucochart.core.android.sync.ServiceGlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.data.repository.LogbookResult
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.glucochart.core.presentation.session.RenewResult
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshConfig
import com.kent1ukr.glucochart.core.presentation.sync.AndroidClock
import com.kent1ukr.glucochart.core.presentation.sync.WakeUpAlarm
import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.testing.FakeSessionRepository
import com.kent1ukr.glucochart.core.testing.testUser
import android.content.Intent
import com.kent1ukr.glucochart.core.data.repository.GraphResult
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.wear.ui.main.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.loadKoinModules
import org.koin.dsl.module
import java.util.concurrent.atomic.AtomicInteger

/**
 * Runs the real foreground service with a fake repository (no network), a 1-second interval and a
 * fake session, so the stored sign-in is neither needed nor touched. Timeouts are generous because
 * emulators can take several seconds to show the activity.
 */
@RunWith(AndroidJUnit4::class)
class GlucoseUpdateServiceDeviceTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private class FakeRepository : GlucoseRepository {
        val refreshes = AtomicInteger()
        @Volatile var result: RefreshResult = RefreshResult.NoData
        override val latest = MutableStateFlow<GlucoseReading?>(null)
        override suspend fun latestOnce(): GlucoseReading? = latest.value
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
        override fun signedOut(reason: SignOutReason) = Unit
        override fun clearSignedOut() = Unit
    }

    private val repo = FakeRepository()
    private val session = FakeSessionRepository(SessionState.SignedIn(testUser()))
    private lateinit var realSession: SessionRepository
    private lateinit var realGlucose: GlucoseRepository
    private val updates = AtomicInteger()
    private lateinit var activity: ActivityScenario<MainActivity>

    @Before
    fun setUp() {
        // The service's notification is only posted with this permission. Granted here so the class
        // passes on its own after a fresh install, not only after a class that grants it.
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
            InstrumentationRegistry.getInstrumentation().targetContext.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        stopRealService()
        realSession = GlobalContext.get().get()
        realGlucose = GlobalContext.get().get()
        loadKoinModules(
            module {
                single<SessionRepository> { session }
                single<GlucoseRepository> { repo }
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
        stopService()
        activity.close()
        // Later test classes in this process get the app's own session again.
        loadKoinModules(
            module {
                single<SessionRepository> { realSession }
                single<GlucoseRepository> { realGlucose }
            }
        )
    }

    // Only once the service is in the foreground (or not running): see stopRealService().
    private fun stopService() {
        context.stopService(Intent(context, GlucoseUpdateService::class.java))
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
        stopService()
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

    /** The service's own notification, if it is showing. */
    private fun serviceNotification(): Notification? =
        context.getSystemService(NotificationManager::class.java).activeNotifications
            .firstOrNull { it.id == SERVICE_NOTIFICATION_ID }?.notification

    private fun Notification.title(): String? = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()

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

    /**
     * A sign-out right after the start, before the service has called startForeground(): the
     * service must start, then stop itself. Stopping it from outside at that moment would crash
     * the app (ForegroundServiceDidNotStartInTimeException), which would end this test run.
     */
    @Test
    fun signOutRightAfterTheStartStopsTheServiceWithoutACrash() {
        assertTrue(ServiceGlucoseUpdateScheduler(context).start())
        session.state.value = SessionState.SignedOut

        assertTrue("service stopped by itself", waitUntil(20_000) { !serviceRunning() })
        Thread.sleep(2_000) // a crash shows up within moments of the stop
        assertFalse("still stopped", serviceRunning())
    }

    @Test
    fun notificationShowsTheLatestReadingAndItsTime() {
        assertTrue(ServiceGlucoseUpdateScheduler(context).start())
        assertTrue("service in foreground", waitUntil(20_000) { serviceRunningInForeground() })
        assertEquals("before a reading", "Glucose updates on", serviceNotification()?.title())

        val measured = System.currentTimeMillis() - 3 * 60_000
        repo.latest.value = reading(measured, 7.8, Trend.RISING)
        assertTrue("value shown", waitUntil(10_000) { serviceNotification()?.title() == "7.8 ↗ mmol/L" })
        assertEquals("measurement time", measured, serviceNotification()?.`when`)

        repo.latest.value = reading(measured + 60_000, 6.4, Trend.FALLING)
        assertTrue("updated in place", waitUntil(10_000) { serviceNotification()?.title() == "6.4 ↘ mmol/L" })
        assertTrue("still ongoing", serviceNotification()!!.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }

    /** Sign-out deletes the readings as the service stops: no update may outlive the service. */
    @Test
    fun noNotificationIsLeftAfterTheServiceStops() {
        assertTrue(ServiceGlucoseUpdateScheduler(context).start())
        assertTrue("service in foreground", waitUntil(20_000) { serviceRunningInForeground() })
        repo.latest.value = reading(System.currentTimeMillis(), 7.8, Trend.STABLE)
        assertTrue("value shown", waitUntil(10_000) { serviceNotification()?.title() == "7.8 → mmol/L" })

        session.state.value = SessionState.SignedOut
        repo.latest.value = null

        assertTrue("service stopped", waitUntil(20_000) { !serviceRunning() })
        Thread.sleep(1_000)
        assertNull("notification removed", serviceNotification())
    }

    private fun reading(timestampMillis: Long, value: Double, trend: Trend) = GlucoseReading(
        patientId = "patient",
        timestampMillis = timestampMillis,
        valueMgDl = value * 18,
        value = value,
        unit = GlucoseUnit.MMOL_L,
        trend = trend,
        isHigh = false,
        isLow = false,
    )

    private companion object {
        const val SERVICE_NOTIFICATION_ID = 1 // GlucoseUpdateService's own id
    }
}
