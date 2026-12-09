package com.kent1ukr.glucochart.wear.ui.complication

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComplicationFetchTest {

    private val old = COMPLICATION_REFRESH_AFTER_MILLIS + 1
    private val fresh = COMPLICATION_REFRESH_AFTER_MILLIS - 1

    @Test
    fun `never fetches while the refresh loop runs`() {
        assertFalse(complicationFetches(signedIn = true, readingAgeMillis = old, loopRunning = true))
        assertFalse(complicationFetches(signedIn = true, readingAgeMillis = null, loopRunning = true))
    }

    @Test
    fun `without the loop it fetches when there is no reading or it is old`() {
        assertTrue(complicationFetches(signedIn = true, readingAgeMillis = null, loopRunning = false))
        assertTrue(complicationFetches(signedIn = true, readingAgeMillis = old, loopRunning = false))
        assertFalse(complicationFetches(signedIn = true, readingAgeMillis = fresh, loopRunning = false))
    }

    @Test
    fun `never fetches when signed out`() {
        assertFalse(complicationFetches(signedIn = false, readingAgeMillis = null, loopRunning = false))
    }
}
