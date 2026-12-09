package com.kent1ukr.glucochart.core.android.notification

import android.app.PendingIntent
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading

/**
 * Which alarms take over the screen (shown over the lock screen, like an alarm clock) and with
 * what. The phone shows low alarms this way; the watch shows none.
 */
interface FullScreenAlarms {
    /** Whether this app shows any alarm full screen; only then is a missing permission a problem. */
    val used: Boolean

    /** The screen to open for this alarm, or null for an ordinary heads-up notification. */
    fun intentFor(type: GlucoseAlertType, reading: GlucoseReading): PendingIntent?

    object None : FullScreenAlarms {
        override val used = false
        override fun intentFor(type: GlucoseAlertType, reading: GlucoseReading): PendingIntent? = null
    }
}
