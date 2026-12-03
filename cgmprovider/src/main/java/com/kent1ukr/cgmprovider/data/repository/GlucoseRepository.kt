package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import kotlinx.coroutines.flow.Flow

interface GlucoseRepository {
    /** The most recent cached reading; emits again whenever a new one is stored. */
    val latest: Flow<GlucoseReading?>

    suspend fun latestOnce(): GlucoseReading?

    /** Fetches the latest measurement from LibreLinkUp and caches it. */
    suspend fun refresh(): RefreshResult
}

sealed interface RefreshResult {
    data class Updated(val reading: GlucoseReading) : RefreshResult
    /** Nobody shares data with this account, or there is no measurement yet. */
    data object NoData : RefreshResult
    data object NotSignedIn : RefreshResult
    /** The server rejected the token (HTTP 401). */
    data object Unauthorized : RefreshResult
    data object NetworkError : RefreshResult
    data class Failed(val status: Int?) : RefreshResult
}
