package com.kent1ukr.cgmprovider.provider.repository

import com.kent1ukr.cgmprovider.provider.model.api.request.UserLoginRequest
import com.kent1ukr.cgmprovider.provider.model.api.responce.UserLogin
import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface LoginApi {
    @POST("/llu/auth/login")
    @Headers("No-Auth: true")
    suspend fun login (@Body credentials : UserLoginRequest) : UserLogin?
}