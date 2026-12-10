package com.kent1ukr.glucochart.phone.ui.disclaimer

import androidx.compose.ui.test.assertIsDisplayed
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
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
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
    private val viewModel = DisclaimerViewModel(store, FixedClock) {} // signing out isn't tested here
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

    private fun waitUntilGone() {
        rule.waitUntil(10_000) {
            rule.onAllNodesWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun allInOrderThenTheTimeIsStored() {
        show()
        rule.runOnIdle { viewModel.checkOnOpen() }

        // First, and the only one that can be declined (which closes the app, so not tapped here).
        waitForTitle(R.string.privacy_policy_label)
        rule.onNodeWithTag(DISCLAIMER_DISAGREE_TAG).assertExists()
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).performClick()
        waitForTitle(R.string.disclaimer_not_medical_title)
        assertEquals(0, rule.onAllNodesWithTag(DISCLAIMER_DISAGREE_TAG).fetchSemanticsNodes().size)
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).performClick()
        waitForTitle(R.string.disclaimer_unofficial_title)
        assertNull("not stored before the last", store.at)
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).performClick()
        waitForTitle(R.string.disclaimer_late_alerts_title)
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).performClick()
        waitForTitle(R.string.disclaimer_privacy_title)
        rule.onNodeWithTag(DISCLAIMER_ACKNOWLEDGE_TAG).performClick()

        waitUntilGone()
        rule.waitUntil(5_000) { store.at != null }
        assertEquals(FixedClock.NOW, store.at)
        assertEquals(0, leftSignIn)
    }

    @Test
    fun backBeforeASignInLeavesTheSignInAndStoresNothing() {
        show()
        rule.runOnIdle { viewModel.checkBeforeSignIn() }
        waitForTitle(R.string.privacy_policy_label)

        Espresso.pressBack()

        waitUntilGone()
        rule.runOnIdle { assertEquals(1, leftSignIn) }
        assertNull(store.at)
    }
}
