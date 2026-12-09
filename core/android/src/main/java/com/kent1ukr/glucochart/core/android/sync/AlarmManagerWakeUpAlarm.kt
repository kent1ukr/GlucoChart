package com.kent1ukr.glucochart.core.android.sync

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.util.Log
import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import com.kent1ukr.glucochart.core.presentation.sync.WakeUpAlarm
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.util.concurrent.TimeUnit

/**
 * Wakes the device for the refresh loop with an [AlarmManager] alarm that also fires in Doze.
 * Exact when the app may set exact alarms, otherwise inexact: Android may then deliver it
 * several minutes late, which is still far better than waiting for the screen to turn on.
 */
class AlarmManagerWakeUpAlarm(private val application: Application) : WakeUpAlarm {

    private val alarmManager get() = application.getSystemService(AlarmManager::class.java)

    private val pendingIntent: PendingIntent
        get() = PendingIntent.getBroadcast(
            application,
            0,
            Intent(application, RefreshAlarmReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    override fun setAt(elapsedMillis: Long) {
        val manager = alarmManager
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        try {
            if (canScheduleExact(manager)) {
                manager.setExactAndAllowWhileIdle(type, elapsedMillis, pendingIntent)
            } else {
                manager.setAndAllowWhileIdle(type, elapsedMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            // The exact-alarm permission was revoked between the check and the call.
            Log.w(TAG, "Exact alarm refused; using an inexact one", e)
            manager.setAndAllowWhileIdle(type, elapsedMillis, pendingIntent)
        }
    }

    override fun cancel() = alarmManager.cancel(pendingIntent)

    private fun canScheduleExact(manager: AlarmManager) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    private companion object {
        const val TAG = "WakeUpAlarm"
    }
}

/**
 * Receives the wake-up alarm. Android holds a wake lock only while [onReceive] runs, so a short
 * one keeps the CPU awake until the loop has started its round (which takes its own wake lock).
 */
class RefreshAlarmReceiver : BroadcastReceiver(), KoinComponent {
    override fun onReceive(context: Context, intent: Intent) {
        context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GlucoChart:refreshAlarm")
            .acquire(HANDOFF_WAKE_LOCK_MILLIS) // released by the timeout
        get<GlucoseRefreshLoop>().wakeUp()
    }

    private companion object {
        val HANDOFF_WAKE_LOCK_MILLIS = TimeUnit.SECONDS.toMillis(10)
    }
}
