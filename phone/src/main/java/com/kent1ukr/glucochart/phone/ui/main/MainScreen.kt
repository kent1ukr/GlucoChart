package com.kent1ukr.glucochart.phone.ui.main

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryStateSource
import com.kent1ukr.glucochart.core.android.notification.AlarmProblem
import com.kent1ukr.glucochart.core.android.notification.RequestNotificationPermission
import com.kent1ukr.glucochart.core.android.notification.readingsSilencedByDnd
import com.kent1ukr.glucochart.core.android.text.ReadingAge
import com.kent1ukr.glucochart.core.android.text.text
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookUiState
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.glucochart.core.presentation.logbook.groupByDay
import com.kent1ukr.glucochart.core.presentation.main.GraphUiState
import com.kent1ukr.glucochart.core.presentation.main.MainUiState
import com.kent1ukr.glucochart.core.presentation.main.MainViewModel
import com.kent1ukr.glucochart.core.ui.chart.ChartColors
import com.kent1ukr.glucochart.core.ui.chart.GlucoseChart
import com.kent1ukr.glucochart.core.ui.chart.GlucoseRangeColors
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.ui.alarmhealth.AlarmWarning
import com.kent1ukr.glucochart.phone.ui.alarmhealth.AlarmWarningCard
import com.kent1ukr.glucochart.phone.ui.alarmhealth.ReadingsSilencedNote
import com.kent1ukr.glucochart.phone.ui.alarmhealth.openSettingsFor
import com.kent1ukr.glucochart.phone.ui.alarmhealth.rememberAlarmDeliveryState
import com.kent1ukr.glucochart.phone.ui.alarmhealth.warning
import com.kent1ukr.glucochart.phone.ui.components.CenteredMessage
import com.kent1ukr.glucochart.phone.ui.components.CenteredProgress
import com.kent1ukr.glucochart.phone.ui.components.PhonePreviews
import com.kent1ukr.glucochart.phone.ui.components.PhoneTopBar
import com.kent1ukr.glucochart.phone.ui.logbook.logbookItems
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.util.Date
import java.time.ZoneId

@Composable
fun MainRoute(
    onSignInClick: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: MainViewModel = koinViewModel(),
    alarmDelivery: AlarmDeliveryStateSource = koinInject(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val delivery = rememberAlarmDeliveryState(alarmDelivery)
    RequestNotificationPermission(signedIn = state is MainUiState.SignedIn)
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onStart() }
    var logbookOpen by rememberSaveable { mutableStateOf(false) }
    // Counts openings, so each one loads the logbook afresh (see LogbookViewModel.onOpened).
    var logbookOpenings by rememberSaveable { mutableIntStateOf(0) }
    val signedIn = state as? MainUiState.SignedIn
    LaunchedEffect(state is MainUiState.SignedOut) {
        if (state is MainUiState.SignedOut) logbookOpen = false
    }
    val logbook = if (logbookOpen && signedIn != null) {
        // Created on the first opening only: a closed list costs no request.
        val logbookViewModel: LogbookViewModel = koinViewModel()
        LaunchedEffect(logbookOpenings, signedIn.name) { logbookViewModel.onOpened(logbookOpenings to signedIn.name) }
        logbookViewModel.uiState.collectAsStateWithLifecycle().value
    } else {
        null
    }
    MainScreen(
        state = state,
        onSignInClick = onSignInClick,
        onSettingsClick = onSettingsClick,
        logbook = logbook,
        onLogbookToggle = {
            if (!logbookOpen) logbookOpenings++
            logbookOpen = !logbookOpen
        },
        onRetry = viewModel::onStart,
        alarmWarning = delivery?.warning(),
        readingsSilenced = delivery?.readingsSilencedByDnd() == true,
        onAlarmProblemClick = { openSettingsFor(context, it) },
    )
}

@Composable
fun MainScreen(
    state: MainUiState,
    onSignInClick: () -> Unit,
    onSettingsClick: () -> Unit,
    logbook: LogbookUiState? = null,
    onLogbookToggle: () -> Unit = {},
    onRetry: () -> Unit = {},
    alarmWarning: AlarmWarning? = null,
    readingsSilenced: Boolean = false,
    onAlarmProblemClick: (AlarmWarning) -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PhoneTopBar(
                title = (state as? MainUiState.SignedIn)?.name ?: stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    if (state is MainUiState.SignedIn) {
                        IconButton(onClick = onSettingsClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.settings_label),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (state) {
            MainUiState.Loading -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) { item { CenteredProgress() } }
            is MainUiState.SignedOut -> LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                item { SignedOutContent(state.reason, onSignInClick) }
            }
            // The card with the chart stays put; only the logbook list under it scrolls.
            is MainUiState.SignedIn -> Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                if (alarmWarning != null) {
                    AlarmWarningCard(alarmWarning, onClick = { onAlarmProblemClick(alarmWarning) })
                } else if (readingsSilenced) {
                    ReadingsSilencedNote()
                }
                when (val graph = state.graph) {
                    GraphUiState.Loading -> CenteredProgress()
                    GraphUiState.NoData -> CenteredMessage(stringResource(R.string.main_graph_no_data))
                    GraphUiState.Error -> ErrorContent(onRetry)
                    is GraphUiState.Loaded -> GlucoseCard(graph.graph, stale = state.stale, nowMillis = state.nowMillis)
                }
                LogbookToggle(open = logbook != null, onClick = onLogbookToggle)
                if (logbook != null) {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                    ) {
                        logbookItems(logbook)
                    }
                }
            }
        }
    }
}

/** The "Logbook" row: opens and closes the list under it. */
@Composable
private fun LogbookToggle(open: Boolean, onClick: () -> Unit) {
    val state = stringResource(if (open) R.string.logbook_expanded else R.string.logbook_collapsed)
    ListItem(
        headlineContent = { Text(stringResource(R.string.logbook_label)) },
        trailingContent = {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.rotate(if (open) -90f else 90f),
            )
        },
        modifier = Modifier
            .padding(top = 8.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = state },
    )
}

@Composable
private fun SignedOutContent(reason: SignOutReason?, onSignInClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(24.dp),
    ) {
        if (reason != null) {
            Text(
                reason.message(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        Text(
            stringResource(R.string.main_signed_out),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onSignInClick) { Text(stringResource(R.string.sign_in_label)) }
    }
}

@Composable
private fun ErrorContent(onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        CenteredMessage(stringResource(R.string.main_graph_error))
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.main_retry)) }
    }
}

@Composable
private fun GlucoseCard(graph: GlucoseGraph, stale: Boolean, nowMillis: Long) {
    val context = LocalContext.current
    val latest = graph.latest
    val time = DateFormat.getTimeFormat(context).format(Date(latest.timestampMillis))
    val age = ReadingAge.of(latest.ageMillis(nowMillis)).text(context)
    val band = graph.bandOf()
    val hours = graph.spanHours()
    val chartDescription = pluralStringResource(R.plurals.chart_description, hours, hours)
    // One spoken sentence instead of the value, arrow and unit read one by one.
    val description = if (stale) {
        stringResource(R.string.main_stale_description, age)
    } else {
        stringResource(R.string.main_reading_description, latest.formattedValue, latest.unit.label, latest.trend.description, age)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Column(Modifier.clearAndSetSemantics { contentDescription = description }) {
                Row(verticalAlignment = Alignment.Bottom) {
                    // An old value must not look current: "--" and its age, like the watch.
                    Text(
                        if (stale) stringResource(R.string.no_value) else latest.formattedValue,
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    if (!stale) {
                        Text(
                            latest.trend.arrow,
                            style = MaterialTheme.typography.displayMedium,
                            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp),
                        )
                        Text(
                            latest.unit.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
                        )
                    }
                }
                Text(
                    if (stale) age else stringResource(R.string.main_measured_at, time) + " · " + age,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (band != null && !stale) {
                RangeChip(band, Modifier.padding(top = 12.dp))
            }
            GlucoseChart(
                graph = graph,
                colors = chartColors(),
                labelStyle = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .padding(top = 16.dp)
                    .semantics { contentDescription = chartDescription },
            )
        }
    }
}

/** The range in words next to a coloured dot: colour alone must not carry the meaning. */
@Composable
private fun RangeChip(band: BandKind, modifier: Modifier = Modifier) {
    val (color, label) = when (band) {
        BandKind.BELOW_TARGET -> GlucoseRangeColors.belowTarget to R.string.range_below
        BandKind.IN_TARGET -> GlucoseRangeColors.inTarget to R.string.range_in
        BandKind.ABOVE_TARGET -> GlucoseRangeColors.aboveTarget to R.string.range_above
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = modifier,
    ) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun chartColors(): ChartColors {
    val line = MaterialTheme.colorScheme.primary
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    return if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        ChartColors.onDark(line = line, label = label)
    } else {
        ChartColors.onLight(line = line, label = label)
    }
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

internal fun previewGraph(nowMillis: Long): GlucoseGraph {
    val values = listOf(6.7, 6.2, 6.4, 7.6, 8.9, 10.1, 9.2, 7.9, 6.9, 6.3, 6.7, 8.6, 8.2, 8.9, 9.6)
    val start = nowMillis - (values.size - 1) * 3_600_000L * 12 / values.size
    val step = 3_600_000L * 12 / values.size
    val points = values.mapIndexed { i, v ->
        GlucoseReading("p", start + i * step, v * 18, v, GlucoseUnit.MMOL_L, Trend.RISING, isHigh = false, isLow = false)
    }
    return GlucoseGraph(points, targetLowMgDl = 70.0, targetHighMgDl = 180.0)
}

@PhonePreviews
@Composable
private fun MainScreenPreview() {
    val now = 1_800_000_000_000L
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 120_000),
            onSignInClick = {}, onSettingsClick = {},
        )
    }
}

@PhonePreviews
@Composable
private fun MainScreenLogbookOpenPreview() {
    val now = 1_800_000_000_000L
    val entries = listOf(30L, 300L, 1_500L).mapIndexed { i, minutesAgo ->
        LogbookEntry(
            GlucoseReading("p", now - minutesAgo * 60_000, 120.0, 6.7, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
            if (i == 0) LogbookEntryKind.LOW_ALARM else LogbookEntryKind.READING,
        )
    }
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 120_000),
            onSignInClick = {}, onSettingsClick = {},
            logbook = LogbookUiState.Loaded(groupByDay(entries, ZoneId.of("UTC"))),
        )
    }
}

@PhonePreviews
@Composable
private fun MainScreenStalePreview() {
    val now = 1_800_000_000_000L
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now + 23 * 60_000L),
            onSignInClick = {}, onSettingsClick = {},
        )
    }
}

@PhonePreviews
@Composable
private fun MainScreenAlarmWarningPreview() {
    val now = 1_800_000_000_000L
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedIn("Anna Smith", GraphUiState.Loaded(previewGraph(now)), nowMillis = now),
            onSignInClick = {}, onSettingsClick = {},
            alarmWarning = AlarmWarning(AlarmProblem.EXACT_ALARMS_OFF),
        )
    }
}

@PhonePreviews
@Composable
private fun MainScreenSignedOutPreview() {
    GlucoChartTheme {
        MainScreen(
            state = MainUiState.SignedOut(SignOutReason.SESSION_EXPIRED),
            onSignInClick = {}, onSettingsClick = {},
        )
    }
}
