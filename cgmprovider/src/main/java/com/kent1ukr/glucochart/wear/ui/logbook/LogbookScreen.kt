package com.kent1ukr.glucochart.wear.ui.logbook

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntry
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookUiState
import com.kent1ukr.glucochart.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.glucochart.core.presentation.logbook.groupByDay
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.core.domain.model.longText
import com.kent1ukr.glucochart.wear.ui.main.LoadingIndicator
import com.kent1ukr.glucochart.wear.ui.theme.GlucoChartTheme
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

// Same hues as the chart's target bands, so an alarm reads like the band it came from.
private val LOW_ALARM_COLOR = Color(0xFFE53935)
private val HIGH_ALARM_COLOR = Color(0xFFFDD835)
private const val ALARM_TINT_ALPHA = 0.25f

@Composable
fun LogbookRoute(viewModel: LogbookViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LogbookScreen(state)
}

@Composable
fun LogbookScreen(state: LogbookUiState) {
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    ScreenScaffold(scrollState = listState) { contentPadding ->
        TransformingLazyColumn(contentPadding = contentPadding, state = listState) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec),
                ) {
                    Text(stringResource(R.string.logbook_label))
                }
            }
            when (state) {
                is LogbookUiState.Loaded -> state.days.forEach { day ->
                    item(key = day.date.toString()) {
                        ListSubHeader(
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                            transformation = SurfaceTransformation(transformationSpec),
                        ) {
                            Text(dayLabel(day.date))
                        }
                    }
                    day.entries.forEach { entry ->
                        item {
                            LogbookRow(
                                entry,
                                Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                            )
                        }
                    }
                }
                else -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, transformationSpec),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (state) {
                            LogbookUiState.Loading -> LoadingIndicator(Modifier.padding(vertical = 24.dp))
                            LogbookUiState.Empty -> Message(stringResource(R.string.logbook_empty))
                            else -> Message(stringResource(R.string.logbook_error))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogbookRow(entry: LogbookEntry, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val time = DateFormat.getTimeFormat(context).format(Date(entry.reading.timestampMillis))
    val alarmColor = when (entry.kind) {
        LogbookEntryKind.LOW_ALARM -> LOW_ALARM_COLOR
        LogbookEntryKind.HIGH_ALARM -> HIGH_ALARM_COLOR
        else -> null
    }
    val (title, subtitle) = when (entry.kind) {
        LogbookEntryKind.READING -> entry.reading.longText() to time
        LogbookEntryKind.LOW_ALARM -> stringResource(R.string.logbook_low_alarm) to "${entry.reading.longText()} · $time"
        LogbookEntryKind.HIGH_ALARM -> stringResource(R.string.logbook_high_alarm) to "${entry.reading.longText()} · $time"
        LogbookEntryKind.OTHER -> stringResource(R.string.logbook_event) to "${entry.reading.longText()} · $time"
    }
    val container = alarmColor?.copy(alpha = ALARM_TINT_ALPHA) ?: MaterialTheme.colorScheme.surfaceContainer
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .padding(vertical = 2.dp)
            .background(container, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(alarmColor ?: MaterialTheme.colorScheme.primary, CircleShape),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate): String {
    val format = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEMMMd"), locale)
    }
    return format.format(date)
}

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
@Composable
private fun LogbookScreenPreview() {
    val now = System.currentTimeMillis()
    fun entry(minutesAgo: Long, value: Double, kind: LogbookEntryKind) = LogbookEntry(
        GlucoseReading("p", now - minutesAgo * 60_000, value * 18, value, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
        kind,
    )
    val entries = listOf(
        entry(30, 3.8, LogbookEntryKind.LOW_ALARM),
        entry(300, 8.9, LogbookEntryKind.READING),
        entry(1_500, 13.6, LogbookEntryKind.HIGH_ALARM),
        entry(1_600, 6.9, LogbookEntryKind.READING),
    )
    GlucoChartTheme { LogbookScreen(LogbookUiState.Loaded(groupByDay(entries, ZoneId.systemDefault()))) }
}

