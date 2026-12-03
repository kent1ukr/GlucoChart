package com.kent1ukr.cgmprovider.data.remote.api

import com.kent1ukr.cgmprovider.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.cgmprovider.data.remote.dto.response.GraphResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface ConnectionsApi {
    @GET("/llu/connections")
    suspend fun connections(): ConnectionsResponse

    @GET("/llu/connections/{patientId}/graph")
    suspend fun graph(@Path("patientId") patientId: String): GraphResponse
}
