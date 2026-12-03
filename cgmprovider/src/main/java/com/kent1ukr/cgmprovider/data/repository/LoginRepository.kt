package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.data.remote.dto.response.UserLogin

interface LoginRepository {
    suspend fun userLogin(login : String, password : String): UserLogin?
}