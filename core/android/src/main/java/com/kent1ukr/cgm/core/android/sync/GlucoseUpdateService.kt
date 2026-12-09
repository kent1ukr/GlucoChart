package com.kent1ukr.cgm.core.android.sync

import com.kent1ukr.cgm.core.presentation.sync.GlucoseRefreshLoop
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
import com.kent1ukr.cgm.core.android.R
import com.kent1ukr.cgm.core.android.notification.openAppIntent
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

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
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            // The "special use" type doesn't exist before Android 14.
            startForeground(NOTIFICATION_ID, buildNotification())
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
        unregisterReceiver(screenOnReceiver)
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private suspend fun <T> withWakeLock(block: suspend () -> T): T {
        val wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "CgmProvider:glucoseRefresh")
        wakeLock.acquire(WAKE_LOCK_TIMEOUT_MILLIS)
        return try {
            block()
        } finally {
            if (wakeLock.isHeld) wakeLock.release()
        }
    }

    private fun buildNotification(): Notification {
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
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(getString(R.string.glucose_updates_title))
            .setContentText(getString(R.string.glucose_updates_text))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    private companion object {
        const val CHANNEL_ID = "glucose_updates"
        const val NOTIFICATION_ID = 1
        val WAKE_LOCK_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(30)
    }
}
