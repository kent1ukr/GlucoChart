package com.kent1ukr.glucochart.phone.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.kent1ukr.glucochart.phone.ui.login.LoginRoute as LoginDestination
import com.kent1ukr.glucochart.phone.ui.main.MainRoute as MainDestination
import com.kent1ukr.glucochart.phone.ui.navigation.LoginRoute
import com.kent1ukr.glucochart.phone.ui.navigation.MainRoute
import com.kent1ukr.glucochart.phone.ui.navigation.PatientsRoute
import com.kent1ukr.glucochart.phone.ui.navigation.SettingsRoute
import com.kent1ukr.glucochart.phone.ui.patients.PatientsRoute as PatientsDestination
import com.kent1ukr.glucochart.phone.ui.settings.SettingsRoute as SettingsDestination
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import com.kent1ukr.glucochart.core.presentation.disclaimer.DisclaimerViewModel
import com.kent1ukr.glucochart.phone.ui.disclaimer.Disclaimers
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PhoneApp() {
    GlucoChartTheme {
        val backStack = rememberNavBackStack(MainRoute)
        val back: () -> Unit = { backStack.removeLastOrNull() }
        // Outside the NavDisplay, so it belongs to the activity and lives across screens.
        val disclaimers: DisclaimerViewModel = koinViewModel()
        // First start and weekly; also when the app comes back to the screen.
        LifecycleStartEffect(disclaimers) {
            disclaimers.checkOnOpen()
            onStopOrDispose { }
        }
        NavDisplay(
            backStack = backStack,
            onBack = back,
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<MainRoute> {
                    MainDestination(
                        onSignInClick = {
                            disclaimers.checkBeforeSignIn()
                            backStack.add(LoginRoute)
                        },
                        onSettingsClick = { backStack.add(SettingsRoute) },
                    )
                }
                entry<LoginRoute> { LoginDestination(onDone = back, onBack = back) }
                entry<SettingsRoute> {
                    SettingsDestination(
                        onBack = back,
                        onPatientClick = { backStack.add(PatientsRoute) },
                        onSignedOut = { backStack.removeAll { it != MainRoute } },
                    )
                }
                entry<PatientsRoute> { PatientsDestination(onDone = back) }
            },
        )
        Disclaimers(
            viewModel = disclaimers,
            onLeaveSignIn = { if (backStack.lastOrNull() == LoginRoute) backStack.removeLastOrNull() },
        )
    }
}
