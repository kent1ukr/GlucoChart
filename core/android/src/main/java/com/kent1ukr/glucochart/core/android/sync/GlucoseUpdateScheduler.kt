package com.kent1ukr.glucochart.core.android.sync

import android.content.Context
import android.content.Intent
import android.util.Log

/** Starts the refresh service. It stops itself on sign-out (see [GlucoseUpdateService]). */
interface GlucoseUpdateScheduler {
    fun start(): Boolean
}

class ServiceGlucoseUpdateScheduler(context: Context) : GlucoseUpdateScheduler {

    private val appContext = context.applicationContext
    private val intent get() = Intent(appContext, GlucoseUpdateService::class.java)

    override fun start(): Boolean = try {
        appContext.startForegroundService(intent)
        true
    } catch (e: IllegalStateException) {
        // ForegroundServiceStartNotAllowedException: since Android 12 a foreground service can't
        // be started while the app is in the background (e.g. when the process was started for a
        // complication, tile or widget request). It is started on the next BOOT_COMPLETED, the next
        // app update (BootReceiver) or the next time the app is opened; until then the surfaces'
        // own update paths keep working.
        Log.w(TAG, "Foreground service not allowed right now", e)
        false
    }

    private companion object {
        const val TAG = "GlucoseUpdateScheduler"
    }
}
