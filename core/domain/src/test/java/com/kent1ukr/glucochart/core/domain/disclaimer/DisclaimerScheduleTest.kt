package com.kent1ukr.glucochart.core.domain.disclaimer

import com.kent1ukr.glucochart.core.domain.disclaimer.DisclaimerSchedule.dueBeforeSignIn
import com.kent1ukr.glucochart.core.domain.disclaimer.DisclaimerSchedule.dueOnOpen
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class DisclaimerScheduleTest {

    private val now = 1_800_000_000_000L
    private val minute = TimeUnit.MINUTES.toMillis(1)
    private val day = TimeUnit.DAYS.toMillis(1)

    @Test
    fun firstStartShowsThem() {
        assertTrue(dueOnOpen(null, now))
        assertTrue(dueBeforeSignIn(null, now))
    }

    @Test
    fun openingTheAppShowsThemAgainAfterAWeek() {
        assertFalse(dueOnOpen(now, now))
        assertFalse(dueOnOpen(now - 6 * day, now))
        assertFalse("exactly 7 days", dueOnOpen(now - 7 * day, now))
        assertTrue(dueOnOpen(now - 7 * day - 1, now))
    }

    @Test
    fun signInShowsThemUnlessAcknowledgedInTheLastTenMinutes() {
        assertFalse(dueBeforeSignIn(now - 1, now))
        assertFalse("exactly 10 min", dueBeforeSignIn(now - 10 * minute, now))
        assertTrue(dueBeforeSignIn(now - 10 * minute - 1, now))
        assertTrue(dueBeforeSignIn(now - day, now))
    }

    @Test
    fun aTimeInTheFutureShowsThem() {
        // The clock was set back after they were acknowledged.
        assertTrue(dueOnOpen(now + minute, now))
        assertTrue(dueBeforeSignIn(now + minute, now))
    }
}
