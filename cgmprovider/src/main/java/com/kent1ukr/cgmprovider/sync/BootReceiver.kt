package com.kent1ukr.cgmprovider.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Only here so Android starts the app after a reboot: MainApplication then restores the session
 * and ComplicationSync starts [GlucoseUpdateService]. Starting a foreground service is allowed
 * right after BOOT_COMPLETED.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The receiver is exported, so check the action: only the system can send BOOT_COMPLETED.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        // Nothing else to do: starting the process is the point (see the class comment).
    }
}
