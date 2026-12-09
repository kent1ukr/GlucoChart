package com.kent1ukr.glucochart.phone.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kent1ukr.glucochart.core.domain.model.Patient
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.presentation.login.LoginError
import com.kent1ukr.glucochart.core.presentation.login.LoginUiState
import com.kent1ukr.glucochart.core.presentation.main.GraphUiState
import com.kent1ukr.glucochart.core.presentation.main.MainUiState
import com.kent1ukr.glucochart.core.presentation.patients.LoadStatus
import com.kent1ukr.glucochart.core.presentation.patients.PatientsUiState
import com.kent1ukr.glucochart.phone.settings.ThemeMode
import com.kent1ukr.glucochart.phone.ui.login.LoginScreen
import com.kent1ukr.glucochart.phone.ui.login.SIGN_IN_BUTTON_TAG
import com.kent1ukr.glucochart.phone.ui.main.MainScreen
import com.kent1ukr.glucochart.phone.ui.main.previewGraph
import com.kent1ukr.glucochart.phone.ui.patients.PatientsScreen
import com.kent1ukr.glucochart.phone.ui.settings.SIGN_OUT_CONFIRM_TAG
import com.kent1ukr.glucochart.phone.ui.settings.SettingsScreen
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookUiState
import com.kent1ukr.glucochart.core.presentation.logbook.groupByDay
import java.time.ZoneId

/** The phone screens with fixed states: what is shown, what TalkBack reads, what taps do. */
@RunWith(AndroidJUnit4::class)
class ScreensTest {

    @get:Rule
    val rule = createComposeRule()

    private val now = 1_800_000_000_000L

    @Test
    fun mainShowsTheReadingAsOneSpokenSentence() {
        var logbookClicks = 0
        rule.setContent {
            GlucoChartTheme {
                MainScreen(
                    state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 120_000),
                    onSignInClick = {}, onSettingsClick = {}, onLogbookToggle = { logbookClicks++ },
                )
            }
        }
        rule.onNodeWithText("Anna Smith").assertIsDisplayed()
        rule.onNode(hasContentDescription("Glucose 9.6 mmol/L, rising, measured 2 min ago")).assertIsDisplayed()
        rule.onNodeWithText("In target").assertIsDisplayed()
        rule.onNode(hasContentDescription("Glucose chart", substring = true)).assertExists()
        rule.onNodeWithContentDescription("Settings").assertIsDisplayed()
        rule.onNodeWithText("Logbook").assert(hasStateDescription("Collapsed")).performClick()
        assertEquals(1, logbookClicks)
    }

    @Test
    fun openLogbookScrollsUnderAFixedChart() {
        val entries = (0 until 60).map { i ->
            LogbookEntry(
                GlucoseReading("p", now - i * 30 * 60_000L, 120.0, 6.7, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
                if (i == 59) LogbookEntryKind.HIGH_ALARM else LogbookEntryKind.READING,
            )
        }
        rule.setContent {
            GlucoChartTheme {
                MainScreen(
                    state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 120_000),
                    onSignInClick = {}, onSettingsClick = {},
                    logbook = LogbookUiState.Loaded(groupByDay(entries, ZoneId.systemDefault())),
                )
            }
        }
        rule.onNodeWithText("Logbook").assert(hasStateDescription("Expanded"))
        rule.onNodeWithText("High alarm").assertDoesNotExist() // the oldest entry, far down the list
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("High alarm"))
        rule.onNodeWithText("High alarm").assertIsDisplayed()
        rule.onNode(hasContentDescription("Glucose chart", substring = true)).assertIsDisplayed()
        rule.onNode(hasContentDescription("Glucose 9.6 mmol/L", substring = true)).assertIsDisplayed()
    }

    @Test
    fun staleReadingShowsDashesAndNoRange() {
        rule.setContent {
            GlucoChartTheme {
                MainScreen(
                    state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 23 * 60_000L),
                    onSignInClick = {}, onSettingsClick = {},
                )
            }
        }
        rule.onNode(hasContentDescription("No recent glucose reading. The last one was 23 min ago.")).assertIsDisplayed()
        rule.onNodeWithText("In target").assertDoesNotExist()
    }

    @Test
    fun signedOutShowsTheReasonAndSignIn() {
        var signInClicks = 0
        rule.setContent {
            GlucoChartTheme {
                MainScreen(
                    state = MainUiState.SignedOut(SignOutReason.SESSION_EXPIRED),
                    onSignInClick = { signInClicks++ }, onSettingsClick = {},
                )
            }
        }
        rule.onNodeWithText("Your session expired. Sign in again.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").assertDoesNotExist()
        rule.onNodeWithText("Sign in").performClick()
        assertEquals(1, signInClicks)
    }

    @Test
    fun loginNeedsBothFieldsAndShowsErrors() {
        rule.setContent {
            GlucoChartTheme {
                LoginScreen(
                    state = LoginUiState(email = "user@example.com", password = ""),
                    onEmailChange = {}, onPasswordChange = {}, onRememberMeChange = {}, onSignIn = {}, onDone = {}, onBack = {},
                )
            }
        }
        rule.onNodeWithTag(SIGN_IN_BUTTON_TAG).assertIsNotEnabled()
    }

    @Test
    fun loginErrorAndRememberMe() {
        var remember: Boolean? = null
        var signIns = 0
        rule.setContent {
            GlucoChartTheme {
                LoginScreen(
                    state = LoginUiState(email = "user@example.com", password = "x", rememberMe = true, error = LoginError.Network),
                    onEmailChange = {}, onPasswordChange = {}, onRememberMeChange = { remember = it },
                    onSignIn = { signIns++ }, onDone = {}, onBack = {},
                )
            }
        }
        rule.onNodeWithText("No connection. Try again.").assertIsDisplayed()
        rule.onNodeWithText("Remember me").performClick()
        assertEquals(false, remember)
        rule.onNodeWithText("Show password").assertIsEnabled().performClick()
        rule.onNodeWithText("Hide password").assertIsDisplayed()
    }

    @Test
    fun patientsMarkTheSelectionAndReportTheChoice() {
        var chosen: String? = null
        rule.setContent {
            GlucoChartTheme {
                PatientsScreen(
                    state = PatientsUiState(
                        patients = listOf(Patient("1", "Anna", "Smith"), Patient("2", "Bob", "Jones")),
                        selectedId = "1",
                        status = LoadStatus.LOADED,
                    ),
                    onSelect = { chosen = it },
                    onBack = {},
                )
            }
        }
        rule.onNodeWithText("Anna Smith").assertIsSelected()
        rule.onNodeWithText("Bob Jones").assertIsNotSelected().performClick()
        assertEquals("2", chosen)
    }

    @Test
    fun signOutAsksFirst() {
        var signedOut = false
        var theme: ThemeMode? = null
        rule.setContent {
            GlucoChartTheme {
                SettingsScreen(
                    patientName = "Anna Smith",
                    themeMode = ThemeMode.SYSTEM,
                    onThemeSelected = { theme = it },
                    onPatientClick = {},
                    onSignOutConfirmed = { signedOut = true },
                    onBack = {},
                )
            }
        }
        rule.onNodeWithText("Anna Smith").assertIsDisplayed()
        rule.onNodeWithText("System default").assertIsSelected()
        rule.onNodeWithText("Dark").performClick()
        assertEquals(ThemeMode.DARK, theme)

        rule.onNodeWithText("Sign out").performClick()
        rule.onNodeWithText("Sign out?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Sign out?").assertDoesNotExist()
        assertTrue(!signedOut)

        rule.onNodeWithText("Sign out").performClick()
        rule.onNodeWithTag(SIGN_OUT_CONFIRM_TAG).performClick()
        assertTrue(signedOut)
    }
}
