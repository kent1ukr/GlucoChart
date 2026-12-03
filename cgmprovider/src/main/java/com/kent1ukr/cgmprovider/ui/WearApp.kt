package com.kent1ukr.cgmprovider.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import com.kent1ukr.cgmprovider.ui.login.LoginRoute as LoginDestination
import com.kent1ukr.cgmprovider.ui.main.MainRoute as MainDestination
import com.kent1ukr.cgmprovider.ui.navigation.LoginRoute
import com.kent1ukr.cgmprovider.ui.navigation.MainRoute
import com.kent1ukr.cgmprovider.ui.theme.CGMWatchTheme

@Composable
fun WearApp() {
    CGMWatchTheme {
        AppScaffold {
            val backStack = rememberNavBackStack(MainRoute)
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    // Gives every destination its own ViewModelStore, cleared when it is popped.
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                // Swipe-to-dismiss (and predictive back on API 36+) instead of a back button.
                sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
                entryProvider = entryProvider {
                    entry<MainRoute> {
                        MainDestination(onLoginClick = { backStack.add(LoginRoute) })
                    }
                    entry<LoginRoute> {
                        LoginDestination(onDone = { backStack.removeLastOrNull() })
                    }
                },
            )
        }
    }
}
