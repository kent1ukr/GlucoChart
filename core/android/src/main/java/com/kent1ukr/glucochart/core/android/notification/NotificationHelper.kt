package com.kent1ukr.glucochart.core.android.notification

import com.kent1ukr.glucochart.core.domain.model.SignOutReason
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
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.longText

class NotificationHelper(
    private val application: Application,
    private val fullScreenAlarms: FullScreenAlarms,
) : GlucoseAlertSink {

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
            .apply {
                // Without the full-screen permission Android shows it as a heads-up instead.
                fullScreenAlarms.intentFor(type, reading)?.let { setFullScreenIntent(it, true) }
            }
            .build()
        // One slot per type: a newer alert replaces the previous one of the same type.
        manager.notify(type.notificationId, notification)
    }

    override fun signalLost(cause: SignalLossCause) {
        if (!canPostNotifications()) {
            Log.w(TAG, "Signal-loss alert not shown: notifications not allowed")
            return
        }
        val (title, text) = when (cause) {
            SignalLossCause.WATCH_OFFLINE -> R.string.signal_lost_offline_title to R.string.signal_lost_offline_text
            SignalLossCause.NO_NEW_DATA -> R.string.signal_lost_no_data_title to R.string.signal_lost_no_data_text
        }
        val notification = Notification.Builder(application, ensureAlertChannel())
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(application.getString(title))
            .setContentText(application.getString(text))
            .setStyle(Notification.BigTextStyle().bigText(application.getString(text)))
            .setShowWhen(true)
            // An alarm like low and high, so Do Not Disturb treats it the same way.
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        manager.notify(SIGNAL_LOST_NOTIFICATION_ID, notification)
    }

    override fun signalRestored() {
        manager.cancel(SIGNAL_LOST_NOTIFICATION_ID)
    }

    override fun signedOut(reason: SignOutReason) {
        if (!canPostNotifications()) {
            Log.w(TAG, "Signed-out notice not shown: notifications not allowed")
            return
        }
        val text = application.getString(
            when (reason) {
                SignOutReason.SESSION_EXPIRED -> R.string.signed_out_notice_session_expired
                SignOutReason.PASSWORD_CHANGED -> R.string.signed_out_notice_password_changed
                SignOutReason.TERMS_NOT_ACCEPTED -> R.string.signed_out_notice_terms
                SignOutReason.APP_VERSION_TOO_OLD -> R.string.signed_out_notice_app_version
            }
        )
        val notification = Notification.Builder(application, ensureAlertChannel())
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(application.getString(R.string.signed_out_notice_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setShowWhen(true)
            // From now on no low or high alarm can come, so it sounds and passes Do Not Disturb
            // like one.
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        manager.notify(SIGNED_OUT_NOTIFICATION_ID, notification)
    }

    override fun clearSignedOut() {
        manager.cancel(SIGNED_OUT_NOTIFICATION_ID)
    }

    override fun clearAll() {
        GlucoseAlertType.entries.forEach { manager.cancel(it.notificationId) }
        manager.cancel(SIGNAL_LOST_NOTIFICATION_ID)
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

    // A routine reading shouldn't sound like an alarm, but it should pop up: on Wear OS only high
    // importance does. It keeps the default notification sound, so Do Not Disturb still silences
    // it. The user can still change it per channel.
    private fun ensureReadingsChannel(): String {
        // Importance can't be raised on an existing channel, so the quieter one is replaced.
        manager.deleteNotificationChannel(OLD_READINGS_CHANNEL_ID)
        manager.createNotificationChannel(
            NotificationChannel(
                READINGS_CHANNEL_ID,
                application.getString(R.string.glucose_readings_channel),
                NotificationManager.IMPORTANCE_HIGH,
            ),
        )
        return READINGS_CHANNEL_ID
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        application,
        0,
        openAppIntent(application),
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
        const val READINGS_CHANNEL_ID = "glucose_readings_popup"
        private const val OLD_READINGS_CHANNEL_ID = "glucose_readings"
        const val NORMAL_NOTIFICATION_ID = 100
        const val HIGH_NOTIFICATION_ID = 101
        const val LOW_NOTIFICATION_ID = 102
        const val SIGNAL_LOST_NOTIFICATION_ID = 103
        const val SIGNED_OUT_NOTIFICATION_ID = 104
        private const val TAG = "GlucoseAlerts"
    }
}
