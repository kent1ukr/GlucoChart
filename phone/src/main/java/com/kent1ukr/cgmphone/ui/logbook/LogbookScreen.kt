package com.kent1ukr.cgmphone.ui.logbook

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import com.kent1ukr.cgm.core.domain.model.GlucoseUnit
import com.kent1ukr.cgm.core.domain.model.LogbookEntry
import com.kent1ukr.cgm.core.domain.model.LogbookEntryKind
import com.kent1ukr.cgm.core.domain.model.Trend
import com.kent1ukr.cgm.core.domain.model.longText
import com.kent1ukr.cgm.core.presentation.logbook.LogbookUiState
import com.kent1ukr.cgm.core.presentation.logbook.LogbookViewModel
import com.kent1ukr.cgm.core.presentation.logbook.groupByDay
import com.kent1ukr.cgm.core.ui.chart.GlucoseRangeColors
import com.kent1ukr.cgmphone.R
import com.kent1ukr.cgmphone.ui.components.CenteredMessage
import com.kent1ukr.cgmphone.ui.components.CenteredProgress
import com.kent1ukr.cgmphone.ui.components.PhonePreviews
import com.kent1ukr.cgmphone.ui.components.PhoneTopBar
import com.kent1ukr.cgmphone.ui.components.SectionHeader
import com.kent1ukr.cgmphone.ui.theme.CgmPhoneTheme
import org.koin.compose.viewmodel.koinViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@Composable
fun LogbookRoute(onBack: () -> Unit, viewModel: LogbookViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LogbookScreen(state, onBack)
}

@Composable
fun LogbookScreen(state: LogbookUiState, onBack: () -> Unit) {
    Scaffold(
        topBar = { PhoneTopBar(title = stringResource(R.string.logbook_label), onBack = onBack) },
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            when (state) {
                is LogbookUiState.Loaded -> state.days.forEach { day ->
                    item(key = day.date.toString()) { SectionHeader(dayLabel(day.date)) }
                    items(day.entries) { entry -> LogbookRow(entry) }
                }
                LogbookUiState.Loading -> item { CenteredProgress() }
                LogbookUiState.Empty -> item { CenteredMessage(stringResource(R.string.logbook_empty)) }
                LogbookUiState.Error -> item { CenteredMessage(stringResource(R.string.logbook_error)) }
            }
        }
    }
}

@Composable
private fun LogbookRow(entry: LogbookEntry) {
    val context = LocalContext.current
    val time = DateFormat.getTimeFormat(context).format(Date(entry.reading.timestampMillis))
    // Same hues as the chart's bands, so an alarm reads like the band it came from.
    val dotColor = when (entry.kind) {
        LogbookEntryKind.LOW_ALARM -> GlucoseRangeColors.belowTarget
        LogbookEntryKind.HIGH_ALARM -> GlucoseRangeColors.aboveTarget
        else -> MaterialTheme.colorScheme.primary
    }
    val kind = stringResource(
        when (entry.kind) {
            LogbookEntryKind.READING -> R.string.logbook_reading
            LogbookEntryKind.LOW_ALARM -> R.string.logbook_low_alarm
            LogbookEntryKind.HIGH_ALARM -> R.string.logbook_high_alarm
            LogbookEntryKind.OTHER -> R.string.logbook_event
        }
    )
    ListItem(
        // One item for TalkBack: "Low alarm, 3.8 ↓ mmol/L, 14:05".
        modifier = Modifier.semantics(mergeDescendants = true) {},
        leadingContent = { Box(Modifier.size(12.dp).background(dotColor, CircleShape)) },
        headlineContent = { Text(entry.reading.longText()) },
        supportingContent = { Text(kind) },
        trailingContent = { Text(time, style = MaterialTheme.typography.bodyMedium) },
    )
}

@Composable
private fun dayLabel(date: LocalDate): String {
    val format = remember {
        val locale = Locale.getDefault()
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEMMMMd"), locale)
    }
    return format.format(date)
}

@PhonePreviews
@Composable
private fun LogbookScreenPreview() {
    val now = 1_800_000_000_000L
    fun entry(minutesAgo: Long, value: Double, kind: LogbookEntryKind) = LogbookEntry(
        GlucoseReading("p", now - minutesAgo * 60_000, value * 18, value, GlucoseUnit.MMOL_L, Trend.STABLE, false, false),
        kind,
    )
    val entries = listOf(
        entry(30, 3.8, LogbookEntryKind.LOW_ALARM),
        entry(300, 8.9, LogbookEntryKind.READING),
        entry(1_500, 13.6, LogbookEntryKind.HIGH_ALARM),
    )
    CgmPhoneTheme { LogbookScreen(LogbookUiState.Loaded(groupByDay(entries, ZoneId.of("UTC"))), onBack = {}) }
}
