package com.kent1ukr.cgmprovider.ui.notification

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import com.kent1ukr.cgmprovider.R
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertType
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.ui.complication.longText
import com.kent1ukr.cgmprovider.ui.main.MainActivity

class NotificationHelper(private val application: Application) : GlucoseAlertSink {

    private val manager = application.getSystemService(NotificationManager::class.java)

    override fun alert(type: GlucoseAlertType, reading: GlucoseReading) {
        if (!canPostNotifications()) {
            Log.w(TAG, "Glucose $type alert not shown: notification permission not granted")
            return
        }
        val channelId = if (type == GlucoseAlertType.NORMAL) ensureReadingsChannel() else ensureAlertChannel()
        val title = application.getString(
            when (type) {
                GlucoseAlertType.NORMAL -> R.string.glucose_alert_normal
                GlucoseAlertType.HIGH -> R.string.glucose_alert_high
                GlucoseAlertType.LOW -> R.string.glucose_alert_low
            }
        )
        val notification = Notification.Builder(application, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(reading.longText())
            .setWhen(reading.timestampMillis)
            .setShowWhen(true)
            .setCategory(if (type == GlucoseAlertType.NORMAL) Notification.CATEGORY_STATUS else Notification.CATEGORY_ALARM)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        // One slot per type: a newer alert replaces the previous one of the same type.
        manager.notify(type.notificationId, notification)
    }

    override fun clearAll() {
        GlucoseAlertType.entries.forEach { manager.cancel(it.notificationId) }
    }

    private fun canPostNotifications(): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            application.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            manager.areNotificationsEnabled()

    // Sound and vibration belong to the channel and can't be changed after it is created, so
    // changing them later needs a new channel id.
    private fun ensureAlertChannel(): String {
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            application.getString(R.string.glucose_alert_channel),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            // Alarm audio attributes use the alarm volume, which stays audible when media is muted.
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
        }
        manager.createNotificationChannel(channel)
        return ALERT_CHANNEL_ID
    }

    // A routine reading shouldn't sound like an alarm; the user can still change it per channel.
    private fun ensureReadingsChannel(): String {
        manager.createNotificationChannel(
            NotificationChannel(
                READINGS_CHANNEL_ID,
                application.getString(R.string.glucose_readings_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        return READINGS_CHANNEL_ID
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        application,
        0,
        Intent(application, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private val GlucoseAlertType.notificationId: Int
        get() = when (this) {
            GlucoseAlertType.NORMAL -> NORMAL_NOTIFICATION_ID
            GlucoseAlertType.HIGH -> HIGH_NOTIFICATION_ID
            GlucoseAlertType.LOW -> LOW_NOTIFICATION_ID
        }

    companion object {
        const val ALERT_CHANNEL_ID = "glucose_alerts"
        const val READINGS_CHANNEL_ID = "glucose_readings"
        const val NORMAL_NOTIFICATION_ID = 100
        const val HIGH_NOTIFICATION_ID = 101
        const val LOW_NOTIFICATION_ID = 102
        private const val TAG = "GlucoseAlerts"
    }
}
