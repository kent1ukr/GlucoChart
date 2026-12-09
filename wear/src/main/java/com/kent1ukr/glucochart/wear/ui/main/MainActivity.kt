package com.kent1ukr.glucochart.wear.ui.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.android.sync.GlucoseUpdateScheduler
import com.kent1ukr.glucochart.wear.ui.WearApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val sessionRepository: SessionRepository by inject()
    private val applicationScope: CoroutineScope by inject()
    private val updateScheduler: GlucoseUpdateScheduler by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            WearApp()
        }
    }

    override fun onStart() {
        super.onStart()
        // If the updates couldn't be started from the background (process started by the watch
        // face), now that the app is visible they can. Starting twice is harmless.
        if (sessionRepository.state.value is SessionState.SignedIn) updateScheduler.start()
    }

    override fun onDestroy() {
        // The user closed the app (swiped it away / pressed back), not a rotation or theme change:
        // a session without "Remember me" ends here. If the process is killed instead, the
        // leftover is removed by SessionRepository.restore() on the next start.
        if (isFinishing && !isChangingConfigurations) {
            applicationScope.launch { sessionRepository.endIfNotPersistent() }
        }
        super.onDestroy()
    }
}
