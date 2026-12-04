package com.kent1ukr.cgmprovider.ui.complication

import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.model.SessionState
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ComplicationSync(
    private val sessionRepository: SessionRepository,
    private val glucoseRepository: GlucoseRepository,
    private val updater: GlucoseSurfaceUpdater,
    private val scheduler: GlucoseUpdateScheduler,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            sessionRepository.state
                .filter { it != SessionState.Unknown }
                .map { (it as? SessionState.SignedIn)?.user?.id }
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
