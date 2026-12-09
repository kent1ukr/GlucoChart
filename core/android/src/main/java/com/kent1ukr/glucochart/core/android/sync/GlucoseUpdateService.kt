package com.kent1ukr.glucochart.core.android.sync

import com.kent1ukr.glucochart.core.presentation.sync.GlucoseRefreshLoop
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.android.notification.openAppIntent
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.longText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/**
 * A foreground service is the only way to keep a short, regular schedule on Wear OS: the
 * complication's own UPDATE_PERIOD_SECONDS is not honoured below ~5 minutes, and faster complication
 * updates need a permission reserved for system apps.
 */
class GlucoseUpdateService : Service(), KoinComponent {

    private val loop: GlucoseRefreshLoop by inject()
    private val sessionRepository: SessionRepository by inject()
    private val glucoseRepository: GlucoseRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var destroyed = false // main thread only

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = loop.wakeUp()
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        // Not onAvailable: right after airplane mode or a Wi-Fi switch the network is connected but
        // can't reach the internet yet, so a request sent then times out and the backoff starts over.
        // VALIDATED means Android has checked that the internet is reachable.
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) loop.networkAvailable()
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Android 14+ requires the type to match the manifest's foregroundServiceType.
            startForeground(
                NOTIFICATION_ID,
                buildNotification(reading = null),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            // The "special use" type doesn't exist before Android 14.
            startForeground(NOTIFICATION_ID, buildNotification(reading = null))
        }
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))
        // Registered for the service's whole life; the loop ignores it unless it's waiting
        // after a network error.
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(networkCallback)
        // The service stops itself on sign-out, and only after startForeground() above: stopping a
        // service started with startForegroundService() before it calls startForeground() crashes
        // the app, so nothing outside the service stops it.
        scope.launch {
            sessionRepository.state.first { it == SessionState.SignedOut }
            stopSelf()
        }
        // The notification shows the newest stored reading. Posting it again under the same id
        // updates it in place; onlyAlertOnce keeps it silent. Posted on the main thread and never
        // after onDestroy(): a post after the stop (sign-out deletes the readings just as the
        // service stops) would leave an ongoing notification that nothing removes.
        scope.launch(Dispatchers.Main) {
            glucoseRepository.latest
                .distinctUntilChanged()
                .catch { Log.e(TAG, "Reading for the notification failed", it) }
                .collect { reading ->
                    if (!destroyed) {
                        getSystemService(NotificationManager::class.java)
                            .notify(NOTIFICATION_ID, buildNotification(reading))
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (job?.isActive != true) {
            job = scope.launch {
                loop.run(::withWakeLock)
                stopSelf() // signed out
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        // The system removes the foreground notification when the service stops, but an update
        // posted just before onDestroy() could bring it back; all posts run on this thread first.
        getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        unregisterReceiver(screenOnReceiver)
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun <T> withWakeLock(block: suspend () -> T): T {
        val wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GlucoChart:glucoseRefresh")
        wakeLock.acquire(WAKE_LOCK_TIMEOUT_MILLIS)
        return try {
            block()
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    /** Before the first reading, a plain "updates on" text; then the value and when it was measured. */
    private fun buildNotification(reading: GlucoseReading?): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.glucose_updates_channel),
                NotificationManager.IMPORTANCE_LOW,
            )
        )
        val openApp = PendingIntent.getActivity(
            this, 0, openAppIntent(this), PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_SERVICE)
        if (reading == null) {
            builder
                .setContentTitle(getString(R.string.glucose_updates_title))
                .setContentText(getString(R.string.glucose_updates_text))
        } else {
            // The measurement time, not the posting time: an old time shows the value is old.
            builder
                .setContentTitle(reading.longText())
                .setContentText(getString(R.string.glucose_updates_text))
                .setWhen(reading.timestampMillis)
                .setShowWhen(true)
        }
        return builder.build()
    }

    private companion object {
        const val TAG = "GlucoseUpdateService"
        const val CHANNEL_ID = "glucose_updates"
        const val NOTIFICATION_ID = 1
        val WAKE_LOCK_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(30)
    }
}
