package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import kotlinx.coroutines.flow.Flow

interface GlucoseRepository {
    val latest: Flow<GlucoseReading?>

    suspend fun latestOnce(): GlucoseReading?

    suspend fun refresh(): RefreshResult

    /** Fetches the chart history and stores it, so [storedGraph] can draw it without the network. */
    suspend fun loadGraph(): GraphResult

    /**
     * The selected patient's stored readings since [sinceMillis], spaced like the app's chart (see
     * [com.kent1ukr.glucochart.core.domain.model.chartReadings]), or null if there are none.
     */
    suspend fun storedGraph(sinceMillis: Long): GlucoseGraph?
}

sealed interface GraphResult {
    data class Loaded(val graph: GlucoseGraph) : GraphResult
    data object NoData : GraphResult
    data object NotSignedIn : GraphResult
    data object Unauthorized : GraphResult
    data object NetworkError : GraphResult
    data class Failed(val status: Int?) : GraphResult
}

sealed interface RefreshResult {
    data class Updated(val reading: GlucoseReading) : RefreshResult
    data object NoData : RefreshResult
    data object NotSignedIn : RefreshResult
    data object Unauthorized : RefreshResult
    data object NetworkError : RefreshResult
    /** [retryAfterMillis] comes from a `Retry-After` header (in seconds), e.g. with HTTP 429. */
    data class Failed(val status: Int?, val retryAfterMillis: Long? = null) : RefreshResult
}
