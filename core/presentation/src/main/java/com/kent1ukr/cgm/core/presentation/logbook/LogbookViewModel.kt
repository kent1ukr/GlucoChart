package com.kent1ukr.cgm.core.presentation.logbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kent1ukr.cgm.core.data.repository.LogbookRepository
import com.kent1ukr.cgm.core.data.repository.LogbookResult
import com.kent1ukr.cgm.core.domain.model.LogbookEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class LogbookDay(val date: LocalDate, val entries: List<LogbookEntry>)

sealed interface LogbookUiState {
    data object Loading : LogbookUiState
    data class Loaded(val days: List<LogbookDay>) : LogbookUiState
    data object Empty : LogbookUiState
    data object Error : LogbookUiState
}

/** Newest day first, newest entry first within a day; days are local dates in [zone]. */
fun groupByDay(entries: List<LogbookEntry>, zone: ZoneId): List<LogbookDay> =
    entries.sortedByDescending { it.reading.timestampMillis }
        .groupBy { Instant.ofEpochMilli(it.reading.timestampMillis).atZone(zone).toLocalDate() }
        .map { (date, dayEntries) -> LogbookDay(date, dayEntries) }

class LogbookViewModel(
    private val logbookRepository: LogbookRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LogbookUiState>(LogbookUiState.Loading)
    val uiState: StateFlow<LogbookUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = when (val result = logbookRepository.load()) {
                is LogbookResult.Loaded ->
                    if (result.entries.isEmpty()) {
                        LogbookUiState.Empty
                    } else {
                        LogbookUiState.Loaded(groupByDay(result.entries, ZoneId.systemDefault()))
                    }
                LogbookResult.NoPatient -> LogbookUiState.Empty
                else -> LogbookUiState.Error
            }
        }
    }
}
