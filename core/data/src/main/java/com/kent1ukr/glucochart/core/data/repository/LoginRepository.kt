package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult

interface LoginRepository {
    suspend fun login(credentials: Credentials): LoginResult
}
