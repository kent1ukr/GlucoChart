package com.kent1ukr.cgmprovider.data.repository

import com.kent1ukr.cgmprovider.domain.model.Credentials
import com.kent1ukr.cgmprovider.domain.model.LoginResult

interface LoginRepository {
    suspend fun login(credentials: Credentials): LoginResult
}
