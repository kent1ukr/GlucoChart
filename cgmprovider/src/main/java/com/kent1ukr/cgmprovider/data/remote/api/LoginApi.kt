package com.kent1ukr.cgmprovider.data.remote.api

import com.kent1ukr.cgmprovider.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.cgmprovider.data.remote.dto.response.UserLogin
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface LoginApi {
    @POST("/llu/auth/login")
    @Headers("No-Auth: true")
    suspend fun login (@Body credentials : UserLoginRequest) : UserLogin?
}