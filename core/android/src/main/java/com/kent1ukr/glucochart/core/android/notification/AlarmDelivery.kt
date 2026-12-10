package com.kent1ukr.glucochart.core.android.notification

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build

/** Something on the device that keeps low, high or signal-loss alarms from reaching the user. */
enum class AlarmProblem {
    /** The notification permission is denied, or the app's notifications are switched off. */
    NOTIFICATIONS_OFF,

    /** The "Glucose alerts" category is blocked or set to silent. */
    ALERTS_MUTED,

    /** Do Not Disturb in a mode that intercepts alarms. */
    DO_NOT_DISTURB,

    /**
     * The app may not set exact alarms (Android 14+ asks the user to allow "Alarms & reminders"),
     * so while the device sleeps readings and alarms can be several minutes late.
     */
    EXACT_ALARMS_OFF,

    /**
     * Alarms that should take over the screen can't (Android 14+ lets the user switch this off).
     * They still arrive as heads-up notifications, so this comes last. Never on the watch.
     */
    FULL_SCREEN_OFF,
}

/** The Android settings that decide whether an alarm notification gets through. */
data class AlarmDeliveryState(
    val permissionGranted: Boolean,
    val notificationsEnabled: Boolean,
    /** Null until the first alert creates the channel; it's created with high importance. */
    val alertChannelImportance: Int?,
    val interruptionFilter: Int,
    /** Whether the Priority Do Not Disturb mode lets alarms through. */
    val alarmsAllowedInPriority: Boolean,
    /** The "Glucose alerts" category's "Override Do Not Disturb" switch; Android honours it in Priority mode. */
    val alertChannelBypassesDnd: Boolean = false,
    /** False only if the app shows alarms full screen and isn't allowed to. */
    val fullScreenAllowed: Boolean = true,
    /** Whether the wake-ups for each refresh can be exact. */
    val exactAlarmsAllowed: Boolean = true,
)

/**
 * Most important first. Alarms only and a Priority mode that allows alarms let the alerts through
 * (they're posted as alarms), and so does any Priority mode once the alerts may override it; Total
 * silence blocks them, and no app can get past it.
 */
fun AlarmDeliveryState.problems(): List<AlarmProblem> = buildList {
    if (!permissionGranted || !notificationsEnabled) add(AlarmProblem.NOTIFICATIONS_OFF)
    val importance = alertChannelImportance
    if (importance != null && importance != NotificationManager.IMPORTANCE_UNSPECIFIED &&
        importance < NotificationManager.IMPORTANCE_DEFAULT
    ) {
        add(AlarmProblem.ALERTS_MUTED)
    }
    val dndBlocks = when (interruptionFilter) {
        NotificationManager.INTERRUPTION_FILTER_NONE -> true
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> !alarmsAllowedInPriority && !alertChannelBypassesDnd
        else -> false
    }
    if (dndBlocks) add(AlarmProblem.DO_NOT_DISTURB)
    if (!exactAlarmsAllowed) add(AlarmProblem.EXACT_ALARMS_OFF)
    if (!fullScreenAllowed) add(AlarmProblem.FULL_SCREEN_OFF)
}

/**
 * Do Not Disturb is on but still lets the alarms through: low and high still sound, while reading
 * notifications (not alarms) are silenced. Only worth a neutral note, not a warning.
 */
fun AlarmDeliveryState.readingsSilencedByDnd(): Boolean =
    interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
        interruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN &&
        AlarmProblem.DO_NOT_DISTURB !in problems()

fun interface AlarmDeliveryStateSource {
    fun read(): AlarmDeliveryState
}

class AndroidAlarmDeliveryStateSource(
    private val application: Application,
    private val fullScreenAlarms: FullScreenAlarms,
) : AlarmDeliveryStateSource {

    private val manager = application.getSystemService(NotificationManager::class.java)

    override fun read(): AlarmDeliveryState {
        val alertChannel = manager.getNotificationChannel(NotificationHelper.ALERT_CHANNEL_ID)
        return state(alertChannel)
    }

    private fun state(alertChannel: NotificationChannel?) = AlarmDeliveryState(
        permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            application.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        notificationsEnabled = manager.areNotificationsEnabled(),
        alertChannelImportance = alertChannel?.importance,
        interruptionFilter = manager.currentInterruptionFilter,
        // Readable without notification policy access; if a device refuses, assume the default.
        alarmsAllowedInPriority = runCatching {
            manager.notificationPolicy.priorityCategories and
                NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS != 0
        }.getOrDefault(true),
        alertChannelBypassesDnd = alertChannel?.canBypassDnd() == true,
        // Before Android 14 the permission is granted at install and can't be turned off.
        fullScreenAllowed = !fullScreenAlarms.used ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            manager.canUseFullScreenIntent(),
        // Before Android 12 exact alarms need no permission.
        exactAlarmsAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            application.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
    )
}
