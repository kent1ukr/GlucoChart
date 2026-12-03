package com.kent1ukr.cgmprovider.ui.complication

import com.kent1ukr.cgmprovider.data.repository.GlucoseRepository
import com.kent1ukr.cgmprovider.data.repository.SessionRepository
import com.kent1ukr.cgmprovider.domain.model.SessionState
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps updates in step with the session: starts the minute-by-minute updates after sign-in (or a
 * restored session), and stops them and shows "Sign in" right after logout.
 */
class ComplicationSync(
    private val sessionRepository: SessionRepository,
    private val glucoseRepository: GlucoseRepository,
    private val updater: ComplicationUpdater,
    private val scheduler: GlucoseUpdateScheduler,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            sessionRepository.state
                .filter { it != SessionState.Unknown }
                .map { (it as? SessionState.SignedIn)?.user?.id } // null = signed out
                .distinctUntilChanged()
                .collect { userId ->
                    if (userId != null) {
                        // The service fetches right away and then every minute. If Android doesn't
                        // allow starting it now (app in background), fetch once here instead.
                        if (!scheduler.start()) {
                            glucoseRepository.refresh()
                            updater.requestUpdateAll()
                        }
                    } else {
                        scheduler.stop()
                        updater.requestUpdateAll()
                    }
                }
        }
    }
}
