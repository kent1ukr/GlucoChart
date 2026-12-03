package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.GlucoseGraph
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import kotlinx.coroutines.flow.Flow

interface GlucoseRepository {
    val latest: Flow<GlucoseReading?>

    suspend fun latestOnce(): GlucoseReading?

    suspend fun refresh(): RefreshResult

    suspend fun loadGraph(): GraphResult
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
    data class Failed(val status: Int?) : RefreshResult
}
