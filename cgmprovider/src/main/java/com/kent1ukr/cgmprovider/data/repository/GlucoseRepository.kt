package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import kotlinx.coroutines.flow.Flow

interface GlucoseRepository {
    val latest: Flow<GlucoseReading?>

    suspend fun latestOnce(): GlucoseReading?

    suspend fun refresh(): RefreshResult
}

sealed interface RefreshResult {
    data class Updated(val reading: GlucoseReading) : RefreshResult
    data object NoData : RefreshResult
    data object NotSignedIn : RefreshResult
    data object Unauthorized : RefreshResult
    data object NetworkError : RefreshResult
    data class Failed(val status: Int?) : RefreshResult
}
