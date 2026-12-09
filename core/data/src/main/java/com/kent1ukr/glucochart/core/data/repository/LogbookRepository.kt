package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.domain.model.LogbookEntry

interface LogbookRepository {
    /** Fetched on every call; the logbook isn't stored. */
    suspend fun load(): LogbookResult

    /**
     * Fetches the logbook and announces entries that appeared since the last check. Returns the
     * announced entries; empty on the first check, on errors and when nothing is new.
     */
    suspend fun checkForNewEntries(): List<LogbookEntry>
}

sealed interface LogbookResult {
    /** Newest first. */
    data class Loaded(val entries: List<LogbookEntry>) : LogbookResult
    data object NoPatient : LogbookResult
    data object NotSignedIn : LogbookResult
    data object Unauthorized : LogbookResult
    data object NetworkError : LogbookResult
    data class Failed(val status: Int?) : LogbookResult
}
