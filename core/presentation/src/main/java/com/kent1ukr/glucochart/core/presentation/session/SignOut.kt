package com.kent1ukr.glucochart.core.presentation.session

import com.kent1ukr.glucochart.core.data.local.CredentialsStore
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Signs out and forgets everything: session, profile, patients and remembered credentials.
 * The update service stops itself once signed out.
 */
fun interface SignOut {
    operator fun invoke()
}

/** Runs in the application scope: the screen that asked usually closes right away. */
class AppSignOut(
    private val sessionRepository: SessionRepository,
    private val credentialsStore: CredentialsStore,
    private val applicationScope: CoroutineScope,
) : SignOut {
    override fun invoke() {
        applicationScope.launch {
            sessionRepository.clear()
            credentialsStore.clear()
        }
    }
}
