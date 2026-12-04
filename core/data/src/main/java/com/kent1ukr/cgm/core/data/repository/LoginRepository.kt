package com.kent1ukr.cgm.core.data.repository

import com.kent1ukr.cgm.core.domain.model.Credentials
import com.kent1ukr.cgm.core.domain.model.LoginResult

interface LoginRepository {
    suspend fun login(credentials: Credentials): LoginResult
}
