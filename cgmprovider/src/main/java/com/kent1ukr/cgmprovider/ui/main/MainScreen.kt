package com.kent1ukr.cgmprovider.ui.main

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.kent1ukr.cgmprovider.R
import com.kent1ukr.cgmprovider.ui.notification.RequestNotificationPermission
import com.kent1ukr.cgmprovider.ui.theme.CGMWatchTheme
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun MainRoute(
    onLoginClick: () -> Unit,
    viewModel: MainViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RequestNotificationPermission(signedIn = state is MainUiState.SignedIn)
    MainScreen(state = state, onLoginClick = onLoginClick, onLogoutClick = viewModel::logout)
}

@Composable
fun MainScreen(
    state: MainUiState,
    onLoginClick: () -> Unit,
    onLogoutClick: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(contentPadding = contentPadding, state = listState) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(
                        text = when (state) {
                            is MainUiState.SignedIn -> stringResource(R.string.main_greeting_user, state.userName)
                            else -> stringResource(R.string.main_screen_label)
                        }
                    )
                }
            }
            item {
                val signedIn = state is MainUiState.SignedIn
                Button(
                    onClick = if (signedIn) onLogoutClick else onLoginClick,
                    // Disabled until the stored session has been checked, to avoid a Login flash.
                    enabled = state != MainUiState.Loading,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(stringResource(if (signedIn) R.string.logout_label else R.string.login_label))
                }
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun MainScreenSignedOutPreview() {
    CGMWatchTheme { MainScreen(state = MainUiState.SignedOut, onLoginClick = {}, onLogoutClick = {}) }
}

@WearPreviewDevices
@Composable
private fun MainScreenSignedInPreview() {
    CGMWatchTheme { MainScreen(state = MainUiState.SignedIn("Anna"), onLoginClick = {}, onLogoutClick = {}) }
}
