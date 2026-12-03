package com.kent1ukr.cgmprovider.provider.repository

import com.kent1ukr.cgmprovider.provider.model.api.responce.UserLogin

interface LoginRepository {
    suspend fun userLogin(login : String, password : String): UserLogin?
}