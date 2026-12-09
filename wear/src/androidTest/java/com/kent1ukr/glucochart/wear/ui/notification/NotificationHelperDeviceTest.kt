package com.kent1ukr.glucochart.wear.ui.notification

import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationHelperDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val helper = NotificationHelper(app, FullScreenAlarms.None)

    private val high = GlucoseReading(
        patientId = "p", timestampMillis = System.currentTimeMillis(), valueMgDl = 250.0, value = 13.9,
        unit = GlucoseUnit.MMOL_L, trend = Trend.RISING, isHigh = true, isLow = false,
    )

    @Before
    fun setUp() {
        instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        helper.clearAll()
        helper.clearSignedOut()
    }

    private fun posted(id: Int) = manager.activeNotifications.firstOrNull { it.id == id }

    // Posting and cancelling are asynchronous in the notification service.
    private fun waitFor(timeoutMillis: Long = 3_000, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMillis
        while (!condition() && System.currentTimeMillis() < end) Thread.sleep(50)
        return condition()
    }

    @Test
    fun highAlertIsPostedAsAlarmOnAlertChannel() {
        helper.alert(GlucoseAlertType.HIGH, high)
        waitFor { posted(NotificationHelper.HIGH_NOTIFICATION_ID) != null }

        val notification = posted(NotificationHelper.HIGH_NOTIFICATION_ID)!!.notification
        assertEquals(NotificationHelper.ALERT_CHANNEL_ID, notification.channelId)
        assertEquals(android.app.Notification.CATEGORY_ALARM, notification.category)
        assertEquals("High glucose", notification.extras.getCharSequence("android.title").toString())
        assertEquals("13.9 ↗ mmol/L", notification.extras.getCharSequence("android.text").toString())

        val channel = manager.getNotificationChannel(NotificationHelper.ALERT_CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals(android.media.AudioAttributes.USAGE_ALARM, channel.audioAttributes.usage)
    }

    @Test
    fun normalAlertPopsUpOnTheReadingsChannelWithoutAlarmSound() {
        helper.alert(GlucoseAlertType.NORMAL, high)
        assertTrue(waitFor { posted(NotificationHelper.NORMAL_NOTIFICATION_ID) != null })

        val notification = posted(NotificationHelper.NORMAL_NOTIFICATION_ID)!!.notification
        assertEquals(NotificationHelper.READINGS_CHANNEL_ID, notification.channelId)
        assertEquals("Glucose reading", notification.extras.getCharSequence("android.title").toString())
        val channel = manager.getNotificationChannel(NotificationHelper.READINGS_CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance) // pops up on Wear
        assertEquals(android.media.AudioAttributes.USAGE_NOTIFICATION, channel.audioAttributes.usage)
        assertEquals(null, manager.getNotificationChannel("glucose_readings")) // the old, quieter one
    }

    @Test
    fun clearAllRemovesEveryAlert() {
        GlucoseAlertType.entries.forEach { helper.alert(it, high) }
        assertTrue(waitFor { manager.activeNotifications.size >= 3 })
        helper.clearAll()
        assertTrue(
            waitFor {
                listOf(
                    NotificationHelper.NORMAL_NOTIFICATION_ID,
                    NotificationHelper.HIGH_NOTIFICATION_ID,
                    NotificationHelper.LOW_NOTIFICATION_ID,
                ).all { posted(it) == null }
            }
        )
    }

    @Test
    fun signalLossIsAnAlarmOnTheAlertChannelAndRestoreRemovesIt() {
        helper.signalLost(SignalLossCause.WATCH_OFFLINE)
        assertTrue(waitFor { posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID) != null })

        val notification = posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID)!!.notification
        assertEquals(NotificationHelper.ALERT_CHANNEL_ID, notification.channelId)
        assertEquals(android.app.Notification.CATEGORY_ALARM, notification.category)
        assertEquals("No connection on the watch", notification.extras.getCharSequence("android.title").toString())

        helper.signalLost(SignalLossCause.NO_NEW_DATA) // same slot
        assertTrue(
            waitFor {
                posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID)?.notification?.extras
                    ?.getCharSequence("android.title")?.toString() == "No new glucose data for 15 min"
            }
        )

        helper.signalRestored()
        assertTrue(waitFor { posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID) == null })
    }

    @Test
    fun clearAllAlsoRemovesTheSignalLossAlert() {
        helper.signalLost(SignalLossCause.NO_NEW_DATA)
        assertTrue(waitFor { posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID) != null })
        helper.clearAll()
        assertTrue(waitFor { posted(NotificationHelper.SIGNAL_LOST_NOTIFICATION_ID) == null })
    }

    @Test
    fun signedOutNoticeIsAnAlarmThatOnlySignInRemoves() {
        helper.signedOut(SignOutReason.PASSWORD_CHANGED)
        assertTrue(waitFor { posted(NotificationHelper.SIGNED_OUT_NOTIFICATION_ID) != null })

        val notification = posted(NotificationHelper.SIGNED_OUT_NOTIFICATION_ID)!!.notification
        assertEquals(NotificationHelper.ALERT_CHANNEL_ID, notification.channelId)
        assertEquals(android.app.Notification.CATEGORY_ALARM, notification.category)
        assertEquals("Signed out: alarms are off", notification.extras.getCharSequence("android.title").toString())
        assertEquals(
            "Your password was changed. Sign in again to get glucose alarms.",
            notification.extras.getCharSequence("android.text").toString(),
        )

        // A patient switch or the sign-out itself clears the glucose alerts, not this notice.
        helper.clearAll()
        Thread.sleep(500)
        assertNotNull(posted(NotificationHelper.SIGNED_OUT_NOTIFICATION_ID))

        helper.clearSignedOut()
        assertTrue(waitFor { posted(NotificationHelper.SIGNED_OUT_NOTIFICATION_ID) == null })
    }
}
