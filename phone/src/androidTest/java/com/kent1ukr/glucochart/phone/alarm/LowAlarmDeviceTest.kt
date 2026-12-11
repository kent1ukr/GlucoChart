package com.kent1ukr.glucochart.phone.alarm

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** A low alarm on the phone is an ordinary alarm notification, like high: nothing takes over the screen. */
@RunWith(AndroidJUnit4::class)
class LowAlarmDeviceTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as Application
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val helper = NotificationHelper(app)

    private val low = GlucoseReading(
        patientId = "p", timestampMillis = System.currentTimeMillis(), valueMgDl = 59.0, value = 3.3,
        unit = GlucoseUnit.MMOL_L, trend = Trend.FALLING, isHigh = false, isLow = true,
    )

    @Before
    fun setUp() {
        instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun tearDown() {
        helper.clearAll()
    }

    private fun posted() = manager.activeNotifications.firstOrNull { it.id == NotificationHelper.LOW_NOTIFICATION_ID }

    @Test
    fun lowAlarmIsAnOrdinaryAlarmNotification() {
        helper.alert(GlucoseAlertType.LOW, low)
        val end = System.currentTimeMillis() + 3_000
        while (posted() == null && System.currentTimeMillis() < end) Thread.sleep(50)

        val notification = posted()!!.notification
        assertEquals(NotificationHelper.ALERT_CHANNEL_ID, notification.channelId)
        assertEquals(Notification.CATEGORY_ALARM, notification.category)
        assertEquals("Low glucose", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertNull(notification.fullScreenIntent)
        assertTrue(notification.contentIntent != null)

        val channel = manager.getNotificationChannel(NotificationHelper.ALERT_CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
        assertEquals(AudioAttributes.USAGE_ALARM, channel.audioAttributes.usage)
    }
}
