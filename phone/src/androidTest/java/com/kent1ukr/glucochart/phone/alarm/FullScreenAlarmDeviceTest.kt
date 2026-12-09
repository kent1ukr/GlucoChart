package com.kent1ukr.glucochart.phone.alarm

import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

/**
 * Posts made-up low and high alarms through the app's real NotificationHelper (the one Koin
 * built, with the phone's full-screen hook) and removes them again.
 */
@RunWith(AndroidJUnit4::class)
class FullScreenAlarmDeviceTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val helper: NotificationHelper = GlobalContext.get().get()
    private val reading = GlucoseReading(
        "test", System.currentTimeMillis(), 58.0, 3.2, GlucoseUnit.MMOL_L, Trend.FALLING, isHigh = false, isLow = true,
    )

    @After
    fun tearDown() {
        manager.cancel(NotificationHelper.LOW_NOTIFICATION_ID)
        manager.cancel(NotificationHelper.HIGH_NOTIFICATION_ID)
    }

    private fun posted(id: Int) = run {
        // notify() is asynchronous; give the system a moment.
        repeat(20) {
            manager.activeNotifications.firstOrNull { it.id == id }?.let { return@run it.notification }
            SystemClock.sleep(100)
        }
        null
    }

    @Test
    fun onlyLowAlarmsTakeOverTheScreen() {
        assumeTrue("notifications must be allowed in the app", manager.areNotificationsEnabled())
        helper.alert(GlucoseAlertType.LOW, reading)
        helper.alert(GlucoseAlertType.HIGH, reading.copy(valueMgDl = 250.0, value = 13.9, isLow = false, isHigh = true))

        val low = assertNotNull(posted(NotificationHelper.LOW_NOTIFICATION_ID))
        val high = assertNotNull(posted(NotificationHelper.HIGH_NOTIFICATION_ID))
        assertNotNull(low.fullScreenIntent)
        assertNull(high.fullScreenIntent)
        assertEquals(NotificationHelper.ALERT_CHANNEL_ID, low.channelId)
    }

    @Test
    fun alarmScreenShowsTheValueAndDismissRemovesTheNotification() {
        assumeTrue("notifications must be allowed in the app", manager.areNotificationsEnabled())
        helper.alert(GlucoseAlertType.LOW, reading)
        assertNotNull(posted(NotificationHelper.LOW_NOTIFICATION_ID))

        val intent = android.content.Intent(context, AlarmActivity::class.java)
            .putExtra(AlarmActivity.EXTRA_VALUE, "3.2 ↘ mmol/L")
            .putExtra(AlarmActivity.EXTRA_TIME_MILLIS, reading.timestampMillis)
        ActivityScenario.launch<AlarmActivity>(intent).use { scenario ->
            compose.onNodeWithText("Low glucose").assertExists()
            compose.onNodeWithText("3.2 ↘ mmol/L").assertExists()
            compose.onNodeWithText("Dismiss").performClick()
            repeat(30) {
                if (scenario.state == Lifecycle.State.DESTROYED) return@repeat
                SystemClock.sleep(100)
            }
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
        repeat(20) {
            if (manager.activeNotifications.none { it.id == NotificationHelper.LOW_NOTIFICATION_ID }) return
            SystemClock.sleep(100)
        }
        throw AssertionError("low alarm notification still showing after Dismiss")
    }

    @Test
    fun alarmScreenClosesWhenTheAlarmIsCleared() {
        assumeTrue("notifications must be allowed in the app", manager.areNotificationsEnabled())
        helper.alert(GlucoseAlertType.LOW, reading)
        assertNotNull(posted(NotificationHelper.LOW_NOTIFICATION_ID))

        val intent = android.content.Intent(context, AlarmActivity::class.java)
            .putExtra(AlarmActivity.EXTRA_VALUE, "3.2 ↘ mmol/L")
        ActivityScenario.launch<AlarmActivity>(intent).use { scenario ->
            SystemClock.sleep(1_500)
            assertEquals(Lifecycle.State.RESUMED, scenario.state) // stays while the alarm is on
            helper.clearAll() // e.g. a patient switch or sign-out
            repeat(30) {
                if (scenario.state == Lifecycle.State.DESTROYED) return@repeat
                SystemClock.sleep(100)
            }
            assertEquals(Lifecycle.State.DESTROYED, scenario.state)
        }
    }

    /**
     * Only meaningful with the screen off (run it after `input keyevent KEYCODE_SLEEP`); skipped
     * otherwise, since a full-screen intent on an unlocked, active phone is shown as a heads-up.
     */
    @Test
    fun lowAlarmWakesTheScreenAndShowsOverTheLockScreen() {
        val power = context.getSystemService(android.os.PowerManager::class.java)
        assumeTrue("screen must be off", !power.isInteractive)
        assumeTrue("notifications must be allowed in the app", manager.areNotificationsEnabled())
        helper.alert(GlucoseAlertType.LOW, reading)
        var shown = false
        repeat(100) {
            shown = power.isInteractive && androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .let { monitor ->
                    var resumed = false
                    androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        resumed = monitor.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                            .any { it is AlarmActivity }
                    }
                    resumed
                }
            if (shown) return@repeat
            SystemClock.sleep(100)
        }
        // Leave the alarm on screen a moment for a screenshot, then clean up.
        SystemClock.sleep(3_000)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().runOnMainSync {
            androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                .filterIsInstance<AlarmActivity>()
                .forEach { it.finish() }
        }
        org.junit.Assert.assertTrue("alarm screen not shown with the screen off", shown)
    }

    private fun <T> assertNotNull(value: T?): T {
        org.junit.Assert.assertNotNull(value)
        return value!!
    }
}
