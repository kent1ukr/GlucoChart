package com.kent1ukr.cgmprovider.data.remote.api

import com.kent1ukr.cgmprovider.data.remote.dto.response.ConnectionsResponse
import retrofit2.http.GET

interface ConnectionsApi {
    /** People sharing their CGM data with this account, each with their latest measurement. */
    @GET("/llu/connections")
    suspend fun connections(): ConnectionsResponse
}
