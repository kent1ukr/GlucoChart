package com.kent1ukr.glucochart.wear.ui.main

import com.kent1ukr.glucochart.core.presentation.main.MainViewModel
import com.kent1ukr.glucochart.core.presentation.main.MainUiState
import com.kent1ukr.glucochart.core.presentation.main.GraphUiState
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.util.Log
import androidx.core.net.toUri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.android.text.ReadingAge
import com.kent1ukr.glucochart.core.domain.model.longText
import com.kent1ukr.glucochart.core.android.text.text
import com.kent1ukr.glucochart.core.ui.chart.ChartColors
import com.kent1ukr.glucochart.core.ui.chart.GlucoseChart
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.AlarmProblem
import com.kent1ukr.glucochart.core.android.notification.RequestNotificationPermission
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryState
import com.kent1ukr.glucochart.core.android.notification.problems
import com.kent1ukr.glucochart.core.android.notification.readingsSilencedByDnd
import org.koin.compose.koinInject
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import org.koin.compose.viewmodel.koinViewModel
import java.util.Date

@Composable
fun MainRoute(
    onLoginClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogbookClick: () -> Unit,
    viewModel: MainViewModel = koinViewModel(),
    alarmDelivery: AlarmDeliveryStateSource = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var delivery by remember { mutableStateOf<AlarmDeliveryState?>(null) }
    RequestNotificationPermission(signedIn = state is MainUiState.SignedIn)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    // On resume rather than start: the permission dialog and the settings screen only pause the app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { delivery = alarmDelivery.read() }
    // Do Not Disturb is switched in quick settings, over the app, without pausing it.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                delivery = alarmDelivery.read()
            }
        }
        val filter = IntentFilter().apply {
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_CHANGED)
        }
        // System broadcasts only, so no export flag is needed.
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
    MainScreen(
        state = state,
        onLoginClick = onLoginClick,
        onSettingsClick = onSettingsClick,
        onLogbookClick = onLogbookClick,
        alarmProblems = delivery?.problems().orEmpty(),
        readingsSilenced = delivery?.readingsSilencedByDnd() == true,
        onAlarmProblemClick = { openAlarmSettings(context, delivery?.problems()?.firstOrNull()) },
    )
}

/**
 * The screen that fixes [problem]: "Alarms & reminders" for exact alarms, otherwise the app's own
 * notification page (on/off and categories); Wear has no per-channel page.
 */
@SuppressLint("WearRecents")
private fun openAlarmSettings(context: Context, problem: AlarmProblem?) {
    val notifications = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    val intents = buildList {
        if (problem == AlarmProblem.EXACT_ALARMS_OFF && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()))
            // Not every watch has that page; the app's info page leads to its permissions.
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
        }
        add(notifications)
    }
    for (intent in intents) {
        // Another app's screen: a Settings task that is already open would otherwise just come back
        // on its last page. WearRecents is about the app's own activities.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            Log.w("MainScreen", "No settings screen for ${intent.action}", e)
        }
    }
}

@Composable
fun MainScreen(
    state: MainUiState,
    onLoginClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLogbookClick: () -> Unit,
    alarmProblems: List<AlarmProblem> = emptyList(),
    readingsSilenced: Boolean = false,
    onAlarmProblemClick: () -> Unit = {},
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
                Text(stringResource(if (signedIn) R.string.settings_label else R.string.sign_in_label))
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
                            is MainUiState.SignedIn -> state.name
                            else -> stringResource(R.string.app_name)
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
            val alarmProblem = alarmProblems.firstOrNull()
            if (state is MainUiState.SignedIn && alarmProblem != null) {
                item {
                    AlarmWarning(
                        problem = alarmProblem,
                        onClick = onAlarmProblemClick,
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                    )
                }
            }
            if (state is MainUiState.SignedIn && alarmProblem == null && readingsSilenced) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center,
                    ) {
                        Message(stringResource(R.string.alarm_health_dnd_readings), verticalPadding = 4.dp, horizontalPadding = 12.dp)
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
                            GraphUiState.Loading -> LoadingIndicator(Modifier.padding(vertical = 24.dp))
                            GraphUiState.Error -> Message(stringResource(R.string.main_graph_error))
                            GraphUiState.NoData -> Message(stringResource(R.string.main_graph_no_data))
                            is GraphUiState.Loaded -> GraphSection(graph.graph, stale = state.stale, nowMillis = state.nowMillis)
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
private fun GraphSection(graph: GlucoseGraph, stale: Boolean, nowMillis: Long) {
    val context = LocalContext.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        // An old value must not look current: "--" and its age, like the tile and complication.
        Text(
            if (stale) stringResource(R.string.complication_no_value) else graph.latest.longText(),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            if (stale) {
                ReadingAge.of(graph.latest.ageMillis(nowMillis)).text(context)
            } else {
                DateFormat.getTimeFormat(context).format(Date(graph.latest.timestampMillis))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GlucoseChart(
            graph = graph,
            colors = ChartColors.onDark(
                line = MaterialTheme.colorScheme.primary,
                label = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            // Small enough that labels 3 hours apart fit next to each other on a small watch.
            labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            modifier = Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun AlarmWarning(
    problem: AlarmProblem,
    onClick: () -> Unit,
    modifier: Modifier,
    transformation: SurfaceTransformation,
) {
    val colors = ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        secondaryContentColor = MaterialTheme.colorScheme.onErrorContainer,
    )
    Button(
        // Settings can't change Do Not Disturb on Wear; the text points to quick settings instead.
        onClick = if (problem == AlarmProblem.DO_NOT_DISTURB) ({}) else onClick,
        modifier = modifier,
        transformation = transformation,
        colors = colors,
        label = { Text(stringResource(R.string.alarm_health_title)) },
        secondaryLabel = {
            Text(
                stringResource(
                    when (problem) {
                        AlarmProblem.NOTIFICATIONS_OFF -> R.string.alarm_health_notifications_off
                        AlarmProblem.ALERTS_MUTED -> R.string.alarm_health_alerts_muted
                        AlarmProblem.DO_NOT_DISTURB -> R.string.alarm_health_dnd
                        AlarmProblem.EXACT_ALARMS_OFF -> R.string.alarm_health_exact_alarms
                        // Never on the watch: it shows no alarm full screen (FullScreenAlarms.None).
                        AlarmProblem.FULL_SCREEN_OFF -> R.string.alarm_health_alerts_muted
                    }
                ),
                maxLines = 4,
            )
        },
    )
}

@Composable
private fun SignOutReason.message(): String = stringResource(
    when (this) {
        SignOutReason.SESSION_EXPIRED -> R.string.signed_out_session_expired
        SignOutReason.PASSWORD_CHANGED -> R.string.signed_out_password_changed
        SignOutReason.TERMS_NOT_ACCEPTED -> R.string.login_error_terms
        SignOutReason.APP_VERSION_TOO_OLD -> R.string.login_error_app_version
    }
)

@Composable
private fun Message(text: String, verticalPadding: Dp = 16.dp, horizontalPadding: Dp = 0.dp) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
    )
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun MainScreenSignedOutPreview() {
    GlucoChartTheme { MainScreen(state = MainUiState.SignedOut(), onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {}) }
}

@WearPreviewDevices
@Composable
private fun MainScreenSessionExpiredPreview() {
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedOut(SignOutReason.SESSION_EXPIRED),
            onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {},
        )
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenAlarmWarningPreview() {
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna", GraphUiState.NoData, nowMillis = 0),
            onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {},
            alarmProblems = listOf(AlarmProblem.NOTIFICATIONS_OFF),
        )
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenDndNotePreview() {
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna", GraphUiState.NoData, nowMillis = 0),
            onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {},
            readingsSilenced = true,
        )
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenLoadingPreview() {
    GlucoChartTheme {
        MainScreen(state = MainUiState.SignedIn("Anna", GraphUiState.Loading, nowMillis = 0), onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {})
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
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn(
                "Anna", GraphUiState.Loaded(GlucoseGraph(points, 70.0, 180.0)), nowMillis = points.last().timestampMillis,
            ),
            onLoginClick = {},
            onSettingsClick = {}, onLogbookClick = {},
        )
    }
}

@WearPreviewDevices
@Composable
private fun MainScreenStalePreview() {
    val start = 1_800_000_000_000L
    val points = listOf(6.7, 7.1, 7.4).mapIndexed { i, v ->
        GlucoseReading("p", start + i * 900_000L, v * 18, v, GlucoseUnit.MMOL_L, Trend.STABLE, isHigh = false, isLow = false)
    }
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn(
                "Anna", GraphUiState.Loaded(GlucoseGraph(points, 70.0, 180.0)),
                nowMillis = points.last().timestampMillis + 23 * 60_000L,
            ),
            onLoginClick = {}, onSettingsClick = {}, onLogbookClick = {},
        )
    }
}
