package com.kent1ukr.glucochart.phone.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateScheduler
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val sessionRepository: SessionRepository by inject()
    private val applicationScope: CoroutineScope by inject()
    private val updateScheduler: GlucoseUpdateScheduler by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PhoneApp()
        }
    }

    override fun onStart() {
        super.onStart()
        // If the updates couldn't be started from the background (e.g. a boot while Android
        // refused a foreground service start), now that the app is visible they can.
        // Starting twice is harmless.
        if (sessionRepository.state.value is SessionState.SignedIn) updateScheduler.start()
    }

    override fun onDestroy() {
        // The user closed the app (back from the main screen or swiped from recents), not a
        // rotation or theme change: a session without "Remember me" ends here, as on the watch.
        // If the process is killed instead, SessionRepository.restore() removes the leftover.
        if (isFinishing && !isChangingConfigurations) {
            applicationScope.launch { sessionRepository.endIfNotPersistent() }
        }
        super.onDestroy()
    }
}
