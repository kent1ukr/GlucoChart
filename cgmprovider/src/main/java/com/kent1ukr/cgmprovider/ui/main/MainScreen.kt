package com.kent1ukr.cgmprovider.ui.main

import com.kent1ukr.cgm.core.presentation.main.MainViewModel
import com.kent1ukr.cgm.core.presentation.main.MainUiState
import com.kent1ukr.cgm.core.presentation.main.GraphUiState
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import com.kent1ukr.cgmprovider.R
import com.kent1ukr.cgm.core.domain.model.GlucoseGraph
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgm.core.domain.model.GlucoseUnit
import com.kent1ukr.cgm.core.domain.model.SignOutReason
import com.kent1ukr.cgm.core.domain.model.Trend
import com.kent1ukr.cgmprovider.ui.complication.longText
import com.kent1ukr.cgmprovider.ui.main.chart.GlucoseChart
import com.kent1ukr.cgmprovider.ui.notification.RequestNotificationPermission
import com.kent1ukr.cgmprovider.ui.theme.CGMWatchTheme
import org.koin.compose.viewmodel.koinViewModel
import java.util.Date

@Composable
fun MainRoute(
    onLoginClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogbookClick: () -> Unit,
    viewModel: MainViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RequestNotificationPermission(signedIn = state is MainUiState.SignedIn)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    MainScreen(
        state = state,
        onLoginClick = onLoginClick,
        onSettingsClick = onSettingsClick,
        onLogbookClick = onLogbookClick,
    )
}

@Composable
fun MainScreen(
    state: MainUiState,
    onLoginClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogbookClick: () -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val signedIn = state is MainUiState.SignedIn
    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(
                onClick = if (signedIn) onSettingsClick else onLoginClick,
                // Disabled until the stored session has been checked, to avoid a Login flash.
                enabled = state != MainUiState.Loading,
            ) {
                Text(stringResource(if (signedIn) R.string.settings_label else R.string.login_label))
            }
        },
    ) { contentPadding ->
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
            val signOutReason = (state as? MainUiState.SignedOut)?.reason
            if (signOutReason != null) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center,
                    ) {
                        Message(signOutReason.message())
                    }
                }
            }
            if (state is MainUiState.SignedIn) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (val graph = state.graph) {
                            GraphUiState.Loading -> SpinningGear(Modifier.padding(vertical = 24.dp))
                            GraphUiState.Error -> Message(stringResource(R.string.main_graph_error))
                            GraphUiState.NoData -> Message(stringResource(R.string.main_graph_no_data))
                            is GraphUiState.Loaded -> GraphSection(graph.graph)
                        }
                    }
                }
                item {
                    Button(
                        onClick = onLogbookClick,
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        colors = ButtonDefaults.filledTonalButtonColors(),
                        label = { Text(stringResource(R.string.logbook_label)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun GraphSection(graph: GlucoseGraph) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(graph.latest.longText(), style = MaterialTheme.typography.titleLarge)
        Text(
            DateFormat.getTimeFormat(context).format(Date(graph.latest.timestampMillis)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GlucoseChart(
            graph = graph,
            modifier = Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun SignOutReason.message(): String = stringResource(
    when (this) {
        SignOutReason.SESSION_EXPIRED -> R.string.signed_out_session_expired
        SignOutReason.PASSWORD_CHANGED -> R.string.signed_out_password_changed
        SignOutReason.TERMS_NOT_ACCEPTED -> R.string.login_error_terms
    }
)

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(vertical = 16.dp),
    )
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun MainScreenSignedOutPreview() {
    CGMWatchTheme { MainScreen(state = MainUiState.SignedOut(), onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {}) }
}

@WearPreviewDevices
@Composable
private fun MainScreenSessionExpiredPreview() {
    CGMWatchTheme {
        MainScreen(
            state = MainUiState.SignedOut(SignOutReason.SESSION_EXPIRED),
            onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {},
        )
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenLoadingPreview() {
    CGMWatchTheme {
        MainScreen(state = MainUiState.SignedIn("Anna", GraphUiState.Loading), onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {})
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenGraphPreview() {
    val start = 1_800_000_000_000L
    val values = listOf(6.7, 6.2, 6.4, 7.6, 8.9, 10.1, 9.2, 7.9, 6.9, 6.3, 6.7, 8.6, 8.2, 8.9, 9.6)
    val points = values.mapIndexed { i, v ->
        GlucoseReading("p", start + i * 900_000L, v * 18, v, GlucoseUnit.MMOL_L, Trend.STABLE, isHigh = false, isLow = false)
    }
    CGMWatchTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna", GraphUiState.Loaded(GlucoseGraph(points, 70.0, 180.0))),
            onLoginClick = {},
            onSettingsClick = {}, onLogbookClick = {},
        )
    }
}
