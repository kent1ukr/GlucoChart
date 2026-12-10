package com.kent1ukr.glucochart.phone.ui.alarmhealth

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryState
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.AlarmProblem
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.core.android.notification.problems
import com.kent1ukr.glucochart.phone.R

/**
 * The alarm settings as they are now: read on resume (the permission dialog and the settings
 * screens only pause the app) and whenever Do Not Disturb changes over the app.
 */
@Composable
fun rememberAlarmDeliveryState(source: AlarmDeliveryStateSource): AlarmDeliveryState? {
    val context = LocalContext.current
    var state by remember { mutableStateOf<AlarmDeliveryState?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { state = source.read() }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                state = source.read()
            }
        }
        val filter = IntentFilter().apply {
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_CHANGED)
        }
        // System broadcasts only, so no export flag is needed.
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    return state
}

/**
 * The most important problem. [totalSilence]: Do Not Disturb blocks everything, so the alert
 * channel's "Override Do Not Disturb" can't help; only changing Do Not Disturb itself does.
 */
data class AlarmWarning(val problem: AlarmProblem, val totalSilence: Boolean = false)

fun AlarmDeliveryState.warning(): AlarmWarning? = problems().firstOrNull()?.let {
    AlarmWarning(it, totalSilence = interruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE)
}

/** A red card naming the most important problem; tapping it opens the setting that fixes it. */
@Composable
fun AlarmWarningCard(problem: AlarmWarning, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.alarm_health_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(
                    when (problem.problem) {
                        AlarmProblem.NOTIFICATIONS_OFF -> R.string.alarm_health_notifications_off
                        AlarmProblem.ALERTS_MUTED -> R.string.alarm_health_alerts_muted
                        AlarmProblem.DO_NOT_DISTURB ->
                            if (problem.totalSilence) R.string.alarm_health_dnd_total else R.string.alarm_health_dnd
                        AlarmProblem.EXACT_ALARMS_OFF -> R.string.alarm_health_exact_alarms
                        AlarmProblem.FULL_SCREEN_OFF -> R.string.alarm_health_full_screen
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Do Not Disturb is on but lets alarms through: a neutral note, not a warning. */
@Composable
fun ReadingsSilencedNote(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.alarm_health_dnd_readings),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

/**
 * The settings screen that fixes [problem]. On a phone the alert channel has its own page, with
 * the sound, importance and "Override Do Not Disturb" switches.
 */
fun openSettingsFor(context: Context, warning: AlarmWarning) {
    val intent = when (warning.problem) {
        AlarmProblem.NOTIFICATIONS_OFF ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        AlarmProblem.DO_NOT_DISTURB if warning.totalSilence -> Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
        AlarmProblem.ALERTS_MUTED, AlarmProblem.DO_NOT_DISTURB -> {
            // The channel exists once the first alert was posted; before that, the app's page.
            val channelExists = context.getSystemService(NotificationManager::class.java)
                .getNotificationChannel(NotificationHelper.ALERT_CHANNEL_ID) != null
            if (channelExists) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.ALERT_CHANNEL_ID)
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        // Only reported on Android 12+ (the phone's minimum), where this page exists.
        AlarmProblem.EXACT_ALARMS_OFF ->
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri())
        // Only reported on Android 14+, where this page exists.
        AlarmProblem.FULL_SCREEN_OFF -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${context.packageName}".toUri())
        } else {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Log.w("AlarmHealth", "No settings screen for $warning", e)
        // Every phone has the app's notification page.
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }
}
