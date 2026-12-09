package com.kent1ukr.glucochart.core.presentation.sync

/**
 * Wakes the device when the refresh loop's next step is due. Coroutine timers only count while
 * the CPU runs, so without this a sleeping watch or phone sends a due request (or a signal-loss
 * alert) only at the next wake-up, such as the screen turning on.
 */
interface WakeUpAlarm {
    /** Replaces any earlier alarm. [elapsedMillis] is on the time base of [Clock.elapsedMillis]. */
    fun setAt(elapsedMillis: Long)

    fun cancel()

    /** For tests and platforms where timers keep running. */
    object None : WakeUpAlarm {
        override fun setAt(elapsedMillis: Long) = Unit
        override fun cancel() = Unit
    }
}
