package com.kent1ukr.glucochart.wear.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import com.kent1ukr.glucochart.wear.ui.login.LoginRoute as LoginDestination
import com.kent1ukr.glucochart.wear.ui.main.MainRoute as MainDestination
import com.kent1ukr.glucochart.wear.ui.logbook.LogbookRoute as LogbookDestination
import com.kent1ukr.glucochart.wear.ui.navigation.LogbookRoute
import com.kent1ukr.glucochart.wear.ui.navigation.LoginRoute
import com.kent1ukr.glucochart.wear.ui.navigation.MainRoute
import com.kent1ukr.glucochart.wear.ui.navigation.PatientsRoute
import com.kent1ukr.glucochart.wear.ui.navigation.SettingsRoute
import com.kent1ukr.glucochart.wear.ui.patients.PatientsRoute as PatientsDestination
import com.kent1ukr.glucochart.wear.ui.settings.SettingsRoute as SettingsDestination
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.wear.ui.disclaimer.Disclaimers
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun WearApp() {
    GlucoChartTheme {
        AppScaffold {
            val backStack = rememberNavBackStack(MainRoute)
            // Outside the NavDisplay, so it belongs to the activity and lives across screens.
            val disclaimers: DisclaimerViewModel = koinViewModel()
            // First start and weekly; also when the app comes back to the screen.
            LifecycleStartEffect(disclaimers) {
                disclaimers.checkOnOpen()
                onStopOrDispose { }
            }
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                // Swipe-to-dismiss (and predictive back on API 36+) instead of a back button.
                sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
                entryProvider = entryProvider {
                    entry<MainRoute> {
                        MainDestination(
                            onLoginClick = {
                                disclaimers.checkBeforeSignIn()
                                backStack.add(LoginRoute)
                            },
                            onSettingsClick = { backStack.add(SettingsRoute) },
                            onLogbookClick = { backStack.add(LogbookRoute) },
                        )
                    }
                    entry<LogbookRoute> {
                        LogbookDestination()
                    }
                    entry<SettingsRoute> {
                        SettingsDestination(
                            onPatientClick = { backStack.add(PatientsRoute) },
                            onLoggedOut = { backStack.removeAll { it != MainRoute } },
                        )
                    }
                    entry<PatientsRoute> {
                        PatientsDestination(onDone = { backStack.removeLastOrNull() })
                    }
                    entry<LoginRoute> {
                        LoginDestination(onDone = { backStack.removeLastOrNull() })
                    }
                },
            )
            Disclaimers(
                viewModel = disclaimers,
                onLeaveSignIn = { if (backStack.lastOrNull() == LoginRoute) backStack.removeLastOrNull() },
            )
        }
    }
}
