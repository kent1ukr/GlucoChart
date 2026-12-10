package com.kent1ukr.glucochart.core.presentation.disclaimer

import com.kent1ukr.glucochart.core.data.local.DisclaimerStore
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class DisclaimerViewModelTest {

    private class FakeStore(var at: Long? = null) : DisclaimerStore {
        var failReads = false
        var failWrites = false
        override suspend fun acknowledgedAt(): Long? = if (failReads) throw IOException("broken") else at
        override suspend fun setAcknowledgedAt(millis: Long) {
            if (failWrites) throw IOException("broken")
            at = millis
        }
    }

    private class FakeClock(var now: Long) : Clock {
        override fun elapsedMillis(): Long = now
        override fun currentTimeMillis(): Long = now
    }

    private val day = TimeUnit.DAYS.toMillis(1)
    private val minute = TimeUnit.MINUTES.toMillis(1)
    private val clock = FakeClock(1_800_000_000_000L)
    private val store = FakeStore()
    private var signOuts = 0
    private val viewModel = DisclaimerViewModel(store, clock) { signOuts++ }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun shown() = viewModel.state.value

    @Test
    fun firstStartShowsAllInOrderAndStoresTheTimeAfterTheLast() {
        viewModel.checkOnOpen()

        assertEquals(DisclaimerState(DisclaimerReason.OPEN, Disclaimer.PRIVACY_POLICY), shown())
        viewModel.acknowledge()
        assertEquals(Disclaimer.NOT_MEDICAL, shown()?.disclaimer)
        viewModel.acknowledge()
        assertEquals(Disclaimer.UNOFFICIAL, shown()?.disclaimer)
        assertNull("not stored before the last", store.at)
        viewModel.acknowledge()
        assertEquals(Disclaimer.LATE_ALERTS, shown()?.disclaimer)
        viewModel.acknowledge()
        assertEquals(Disclaimer.PRIVACY, shown()?.disclaimer)
        viewModel.acknowledge()

        assertNull(shown())
        assertEquals(clock.now, store.at)
    }

    @Test
    fun openingTheAppWithinAWeekShowsNothing() {
        store.at = clock.now - 6 * day
        viewModel.checkOnOpen()
        assertNull(shown())
    }

    @Test
    fun openingTheAppAfterAWeekShowsThemAgain() {
        store.at = clock.now - 8 * day
        viewModel.checkOnOpen()
        assertEquals(DisclaimerState(DisclaimerReason.OPEN, Disclaimer.PRIVACY_POLICY), shown())
    }

    @Test
    fun signInRightAfterTheFirstStartSkipsThem() {
        viewModel.checkOnOpen()
        repeat(Disclaimer.entries.size) { viewModel.acknowledge() }
        clock.now += 9 * minute

        viewModel.checkBeforeSignIn()

        assertNull(shown())
    }

    @Test
    fun signInLaterShowsThemEvenWithinTheWeek() {
        store.at = clock.now - 11 * minute
        viewModel.checkBeforeSignIn()
        assertEquals(DisclaimerState(DisclaimerReason.SIGN_IN, Disclaimer.PRIVACY_POLICY), shown())
    }

    @Test
    fun leavingWithoutAcknowledgingStoresNothingAndShowsThemNextTime() {
        viewModel.checkOnOpen()
        viewModel.acknowledge()
        viewModel.dismiss()

        assertNull(shown())
        assertEquals("only Disagree signs out", 0, signOuts)
        assertNull(store.at)
        viewModel.checkOnOpen()
        assertEquals(Disclaimer.PRIVACY_POLICY, shown()?.disclaimer)
    }

    @Test
    fun disagreeingWithThePrivacyPolicySignsOutStoresNothingAndShowsItFirstNextTime() {
        viewModel.checkOnOpen()
        viewModel.disagree() // the dialog then closes the app

        assertNull(shown())
        assertEquals(1, signOuts)
        assertNull(store.at)
        viewModel.checkOnOpen()
        assertEquals(Disclaimer.PRIVACY_POLICY, shown()?.disclaimer)
    }

    @Test
    fun aSecondCheckWhileShowingKeepsTheCurrentOne() {
        viewModel.checkOnOpen()
        viewModel.acknowledge()

        viewModel.checkBeforeSignIn()
        viewModel.checkOnOpen()

        assertEquals(DisclaimerState(DisclaimerReason.OPEN, Disclaimer.NOT_MEDICAL), shown())
    }

    @Test
    fun anUnreadableTimeShowsThem() {
        store.at = clock.now
        store.failReads = true
        viewModel.checkOnOpen()
        assertEquals(Disclaimer.PRIVACY_POLICY, shown()?.disclaimer)
    }

    @Test
    fun aFailedSaveStillClosesThem() {
        store.failWrites = true
        viewModel.checkOnOpen()
        repeat(Disclaimer.entries.size) { viewModel.acknowledge() }
        assertNull(shown())
        assertNull(store.at)
    }
}
