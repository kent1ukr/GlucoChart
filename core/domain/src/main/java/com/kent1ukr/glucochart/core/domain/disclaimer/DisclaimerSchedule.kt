package com.kent1ukr.glucochart.core.domain.disclaimer

import java.util.concurrent.TimeUnit

/**
 * When the disclaimers (not a medical device, unofficial app, alerts can be late) are shown.
 * [acknowledgedAtMillis] is when the user last went through all of them, or null if never.
 */
object DisclaimerSchedule {

    val REPEAT_AFTER_MILLIS: Long = TimeUnit.DAYS.toMillis(7)

    /** Right after a first start, the sign-in screen doesn't show them all again. */
    val SIGN_IN_SKIP_MILLIS: Long = TimeUnit.MINUTES.toMillis(10)

    /** When the app is opened or comes back to the screen: on the first start, then weekly. */
    fun dueOnOpen(acknowledgedAtMillis: Long?, nowMillis: Long): Boolean =
        !acknowledgedWithin(acknowledgedAtMillis, nowMillis, REPEAT_AFTER_MILLIS)

    /** Before every sign-in, unless they were just acknowledged. */
    fun dueBeforeSignIn(acknowledgedAtMillis: Long?, nowMillis: Long): Boolean =
        !acknowledgedWithin(acknowledgedAtMillis, nowMillis, SIGN_IN_SKIP_MILLIS)

    // A time in the future means the clock was set back: show them rather than wait for the
    // clock to catch up.
    private fun acknowledgedWithin(acknowledgedAtMillis: Long?, nowMillis: Long, windowMillis: Long): Boolean =
        acknowledgedAtMillis != null && nowMillis - acknowledgedAtMillis in 0..windowMillis
}
