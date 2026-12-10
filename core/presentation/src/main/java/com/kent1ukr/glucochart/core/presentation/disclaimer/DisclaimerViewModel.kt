package com.kent1ukr.glucochart.core.presentation.disclaimer

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.glucochart.core.data.local.DisclaimerStore
import com.kent1ukr.glucochart.core.domain.disclaimer.DisclaimerSchedule
import com.kent1ukr.glucochart.core.presentation.session.SignOut
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Why the disclaimers are showing; decides what leaving them without acknowledging does. */
enum class DisclaimerReason {
    /** First start or the weekly reminder: leaving closes the app. */
    OPEN,

    /** The sign-in screen was opened: leaving goes back without signing in. */
    SIGN_IN,
}

/** In the order shown. [PRIVACY_POLICY] is first and can be declined, which closes the app. */
enum class Disclaimer { PRIVACY_POLICY, NOT_MEDICAL, UNOFFICIAL, LATE_ALERTS, PRIVACY }

/** The disclaimer on screen, one at a time. */
data class DisclaimerState(val reason: DisclaimerReason, val disclaimer: Disclaimer)

/**
 * Shows the disclaimers one after another; the time is stored only once the last one is
 * acknowledged. Scoped to the activity, so a rotation keeps the one on screen.
 */
class DisclaimerViewModel(
    private val store: DisclaimerStore,
    private val clock: Clock,
    private val signOut: SignOut,
) : ViewModel() {

    private val _state = MutableStateFlow<DisclaimerState?>(null)
    val state: StateFlow<DisclaimerState?> = _state.asStateFlow()

    /** The app was opened or came back to the screen. */
    fun checkOnOpen() = check(DisclaimerReason.OPEN, DisclaimerSchedule::dueOnOpen)

    /** The sign-in screen is being opened. */
    fun checkBeforeSignIn() = check(DisclaimerReason.SIGN_IN, DisclaimerSchedule::dueBeforeSignIn)

    private fun check(reason: DisclaimerReason, due: (Long?, Long) -> Boolean) {
        if (_state.value != null) return // already showing; one set at a time
        viewModelScope.launch {
            val acknowledgedAt = try {
                store.acknowledgedAt()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Reading the disclaimer time failed", e)
                null // shown again rather than skipped
            }
            if (_state.value == null && due(acknowledgedAt, clock.currentTimeMillis())) {
                _state.value = DisclaimerState(reason, Disclaimer.entries.first())
            }
        }
    }

    /** "I understand": the next one, or done after the last. */
    fun acknowledge() {
        val current = _state.value ?: return
        val next = Disclaimer.entries.getOrNull(current.disclaimer.ordinal + 1)
        if (next != null) {
            _state.value = current.copy(disclaimer = next)
            return
        }
        _state.value = null
        viewModelScope.launch {
            try {
                store.setAcknowledgedAt(clock.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Saving the disclaimer time failed", e) // shown again next time
            }
        }
    }

    /**
     * "Disagree" on the privacy policy: signs out and forgets everything, as Settings does; the
     * caller closes the app. Nothing is stored, so the policy is asked for again next time.
     */
    fun disagree() {
        _state.value = null
        signOut()
    }

    /** Left without acknowledging (Back or a swipe); the caller closes the app or the sign-in. */
    fun dismiss() {
        _state.value = null
    }

    private companion object {
        const val TAG = "Disclaimers"
    }
}
