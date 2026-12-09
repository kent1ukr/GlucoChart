package com.kent1ukr.glucochart.core.android.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.util.concurrent.TimeUnit

/**
 * Starts [GlucoseUpdateService] after a reboot or an update of the app, when signed in. Starting a
 * foreground service is allowed right after BOOT_COMPLETED and MY_PACKAGE_REPLACED, but not from
 * most other broadcasts. The process may already be running by then (a widget, tile or
 * complication update can start it first, and SessionSync's start is refused there), so the
 * receiver starts the service itself instead of relying on the application's start-up. Without
 * the update case, an update (which stops the app) would stop glucose updates until the app is
 * opened.
 */
class BootReceiver : BroadcastReceiver(), KoinComponent {
    private val sessionRepository: SessionRepository by inject()
    private val scheduler: GlucoseUpdateScheduler by inject()

    override fun onReceive(context: Context, intent: Intent) {
        // The receiver is exported, so check the action: only the system sends these two.
        if (!startsUpdates(intent.action)) return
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
                Log.w(TAG, "Could not start glucose updates after ${intent.action}", e)
            } finally {
                pending.finish()
            }
        }
    }

    internal companion object {
        /** The broadcasts after which the app has to start its updates itself. */
        fun startsUpdates(action: String?): Boolean =
            action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED


        private const val TAG = "BootReceiver"
        private val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(5)
    }
}
