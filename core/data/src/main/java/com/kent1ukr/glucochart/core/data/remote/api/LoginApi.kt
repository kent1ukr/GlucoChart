package com.kent1ukr.glucochart.core.data.remote.api

import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.glucochart.core.data.remote.dto.response.UserLogin
import com.kent1ukr.glucochart.core.data.remote.interceptor.RegionHostInterceptor
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

interface LoginApi {
    @POST("/llu/auth/login")
    @Headers("No-Auth: true")
    suspend fun login (@Body credentials : UserLoginRequest) : UserLogin?

    /** The same login on a regional server, after the global one redirected there. */
    @POST("/llu/auth/login")
    @Headers("No-Auth: true")
    suspend fun loginInRegion(
        @Header(RegionHostInterceptor.REGION_HEADER) region: String,
        @Body credentials: UserLoginRequest,
    ): UserLogin?
}