package com.kent1ukr.cgmprovider.data.remote.api

import com.kent1ukr.cgmprovider.data.remote.dto.response.ConnectionsResponse
import retrofit2.http.GET

interface ConnectionsApi {
    @GET("/llu/connections")
    suspend fun connections(): ConnectionsResponse
}
