package com.kent1ukr.cgmprovider.provider.rest

import com.kent1ukr.cgmprovider.provider.model.api.responce.UserLogin
import retrofit2.http.GET

interface UserLogin {
    @GET("userLogin")
    suspend fun getUserLoginData(): UserLogin  // Coroutine support
}