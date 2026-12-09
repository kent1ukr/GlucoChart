package com.kent1ukr.glucochart.core.data.remote.api

import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.LogbookResponse
import retrofit2.http.GET
import retrofit2.http.Path

interface ConnectionsApi {
    @GET("/llu/connections")
    suspend fun connections(): ConnectionsResponse

    @GET("/llu/connections/{patientId}/graph")
    suspend fun graph(@Path("patientId") patientId: String): GraphResponse

    /** About the last two weeks of readings and alarms, newest first. */
    @GET("/llu/connections/{patientId}/logbook")
    suspend fun logbook(@Path("patientId") patientId: String): LogbookResponse
}
