package com.kent1ukr.cgmphone.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.kent1ukr.cgmphone.ui.logbook.LogbookRoute as LogbookDestination
import com.kent1ukr.cgmphone.ui.login.LoginRoute as LoginDestination
import com.kent1ukr.cgmphone.ui.main.MainRoute as MainDestination
import com.kent1ukr.cgmphone.ui.navigation.LogbookRoute
import com.kent1ukr.cgmphone.ui.navigation.LoginRoute
import com.kent1ukr.cgmphone.ui.navigation.MainRoute
import com.kent1ukr.cgmphone.ui.navigation.PatientsRoute
import com.kent1ukr.cgmphone.ui.navigation.SettingsRoute
import com.kent1ukr.cgmphone.ui.patients.PatientsRoute as PatientsDestination
import com.kent1ukr.cgmphone.ui.settings.SettingsRoute as SettingsDestination
import com.kent1ukr.cgmphone.ui.theme.CgmPhoneTheme

@Composable
fun PhoneApp() {
    CgmPhoneTheme {
        val backStack = rememberNavBackStack(MainRoute)
        val back: () -> Unit = { backStack.removeLastOrNull() }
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
                        onSignInClick = { backStack.add(LoginRoute) },
                        onSettingsClick = { backStack.add(SettingsRoute) },
                        onLogbookClick = { backStack.add(LogbookRoute) },
                    )
                }
                entry<LoginRoute> { LoginDestination(onDone = back, onBack = back) }
                entry<LogbookRoute> { LogbookDestination(onBack = back) }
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
    }
}
