package com.kent1ukr.cgmphone.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.kent1ukr.cgmphone.ui.main.MainScreen
import com.kent1ukr.cgmphone.ui.navigation.MainRoute
import com.kent1ukr.cgmphone.ui.navigation.SettingsRoute
import com.kent1ukr.cgmphone.ui.settings.SettingsRoute as SettingsDestination
import com.kent1ukr.cgmphone.ui.theme.CgmPhoneTheme

@Composable
fun PhoneApp() {
    CgmPhoneTheme {
        val backStack = rememberNavBackStack(MainRoute)
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<MainRoute> {
                    MainScreen(onSettingsClick = { backStack.add(SettingsRoute) })
                }
                entry<SettingsRoute> {
                    SettingsDestination(onBack = { backStack.removeLastOrNull() })
                }
            },
        )
    }
}
