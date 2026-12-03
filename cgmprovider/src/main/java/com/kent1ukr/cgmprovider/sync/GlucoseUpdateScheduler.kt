package com.kent1ukr.cgmprovider.sync

import android.content.Context
import android.content.Intent
import android.util.Log

interface GlucoseUpdateScheduler {
    /** Starts the minute-by-minute updates. Returns false if Android didn't allow it right now. */
    fun start(): Boolean
    fun stop()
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
        // complication request). It is started the next time the app is opened, and until then
        // the complication's own 5-minute updates keep working.
        Log.w(TAG, "Foreground service not allowed right now", e)
        false
    }

    override fun stop() {
        appContext.stopService(intent)
    }

    private companion object {
        const val TAG = "GlucoseUpdateScheduler"
    }
}
