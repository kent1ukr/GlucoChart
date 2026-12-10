package com.kent1ukr.glucochart.wear.ui.disclaimer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.glucochart.core.android.R
import com.kent1ukr.glucochart.core.data.local.DisclaimerStore
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.core.presentation.sync.Clock
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real dialogs with a store in memory: the order, the stored time, and Back before a sign-in.
 * (Back on the first start closes the app, which would end the test's own activity.)
 */
@RunWith(AndroidJUnit4::class)
class DisclaimerDeviceTest {

    @get:Rule
    val rule = createComposeRule()

    private class MemoryStore : DisclaimerStore {
        @Volatile var at: Long? = null
        override suspend fun acknowledgedAt(): Long? = at
        override suspend fun setAcknowledgedAt(millis: Long) { at = millis }
    }

    private object FixedClock : Clock {
        const val NOW = 1_800_000_000_000L
        override fun elapsedMillis(): Long = NOW
        override fun currentTimeMillis(): Long = NOW
    }

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = MemoryStore()
    private val viewModel = DisclaimerViewModel(store, FixedClock)
    private var leftSignIn = 0

    private fun show() {
        rule.setContent {
            GlucoChartTheme { Disclaimers(viewModel, onLeaveSignIn = { leftSignIn++ }) }
        }
    }

    private fun waitForTitle(title: Int) {
        val text = context.getString(title)
        rule.waitUntil(10_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(text).assertIsDisplayed()
    }

    /**
     * As a user does on a small watch: swipe up to the end of the text, where the button sits
     * below the list, then tap it.
     */
    private fun acknowledge() {
        repeat(3) { rule.onNode(hasScrollAction()).performTouchInput { swipeUp() } }
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).assertIsDisplayed().performClick()
    }

    private fun waitUntilGone() {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun allInOrderThenTheTimeIsStored() {
        show()
        rule.runOnIdle { viewModel.checkOnOpen() }

        waitForTitle(R.string.disclaimer_not_medical_title)
        acknowledge()
        // Opens at its top, so the title shows and the button isn't under the finger.
        waitForTitle(R.string.disclaimer_unofficial_title)
        assertNull("not stored before the last", store.at)
        acknowledge()
        waitForTitle(R.string.disclaimer_late_alerts_title)
        acknowledge()
        waitForTitle(R.string.disclaimer_privacy_title)
        acknowledge()

        waitUntilGone()
        rule.waitUntil(5_000) { store.at != null }
        assertEquals(FixedClock.NOW, store.at)
        assertEquals(0, leftSignIn)
    }

    @Test
    fun backBeforeASignInLeavesTheSignInAndStoresNothing() {
        show()
        rule.runOnIdle { viewModel.checkBeforeSignIn() }
        waitForTitle(R.string.disclaimer_not_medical_title)

        Espresso.pressBack()

        waitUntilGone()
        rule.runOnIdle { assertEquals(1, leftSignIn) }
        assertNull(store.at)
    }
}
