package com.kent1ukr.cgmprovider.ui.complication

import com.kent1ukr.cgm.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.model.SessionState
import com.kent1ukr.cgm.core.data.repository.RefreshResult
import com.kent1ukr.cgm.core.presentation.session.RenewResult
import com.kent1ukr.cgm.core.presentation.session.SessionRenewer
import com.kent1ukr.cgmprovider.sync.GlucoseUpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ComplicationSync(
    private val sessionRepository: SessionRepository,
    private val glucoseRepository: GlucoseRepository,
    private val logbookRepository: LogbookRepository,
    private val alertSink: GlucoseAlertSink,
    private val updater: GlucoseSurfaceUpdater,
    private val scheduler: GlucoseUpdateScheduler,
    private val scope: CoroutineScope,
    private val renewer: SessionRenewer,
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
                            if (glucoseRepository.refresh() == RefreshResult.Unauthorized &&
                                renewer.renew() == RenewResult.Renewed
                            ) {
                                glucoseRepository.refresh()
                            }
                            updater.requestUpdateAll()
                            logbookRepository.checkForNewEntries()
                        }
                    } else {
                        scheduler.stop()
                        updater.requestUpdateAll()
                        // Alarms on screen belong to the account that just signed out.
                        alertSink.clearAll()
                    }
                }
        }
    }
}
