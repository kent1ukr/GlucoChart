package com.kent1ukr.glucochart.core.android.sync

import com.kent1ukr.glucochart.core.presentation.GlucoseSurfaceUpdater
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.LogbookRepository
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.data.repository.RefreshResult
import com.kent1ukr.glucochart.core.presentation.session.RenewResult
import com.kent1ukr.glucochart.core.presentation.session.SessionRenewer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SessionSync(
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
                        alertSink.clearSignedOut()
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
                        // The service sees the sign-out itself and stops.
                        updater.requestUpdateAll()
                        // Alarms on screen belong to the account that just signed out.
                        alertSink.clearAll()
                        // Signed out by the app itself (B1): alarms stop now, so say so. The reason
                        // is set before the signed-out state is published; null for the user's own
                        // sign-out and after a restart of the app.
                        sessionRepository.signOutReason.value?.let(alertSink::signedOut)
                    }
                }
        }
    }
}
