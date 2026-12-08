package com.kent1ukr.cgm.core.android.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/**
 * Starts [GlucoseUpdateService] after a reboot when signed in. Starting a foreground service is
 * allowed right after BOOT_COMPLETED, but not from most other broadcasts. The process may already
 * be running by then (a widget, tile or complication update can start it first, and SessionSync's
 * start is refused there), so the receiver starts the service itself instead of relying on the
 * application's start-up.
 */
class BootReceiver : BroadcastReceiver(), KoinComponent {
    private val sessionRepository: SessionRepository by inject()
    private val scheduler: GlucoseUpdateScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        // The receiver is exported, so check the action: only the system can send BOOT_COMPLETED.
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Right after a process start the stored session is still being read.
                val state = withTimeoutOrNull(SESSION_TIMEOUT_MILLIS) {
                    sessionRepository.state.first { it != SessionState.Unknown }
                }
                // A second start of a running service is harmless.
                if (state is SessionState.SignedIn) scheduler.start()
            } catch (e: Exception) {
                Log.w(TAG, "Could not start glucose updates after boot", e)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "BootReceiver"
        val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(5)
    }
}
