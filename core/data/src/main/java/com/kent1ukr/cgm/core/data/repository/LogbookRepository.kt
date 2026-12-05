package com.kent1ukr.cgm.core.data.repository

import com.kent1ukr.cgm.core.domain.model.LogbookEntry

interface LogbookRepository {
    /** Fetched on every call; the logbook isn't stored. */
    suspend fun load(): LogbookResult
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
