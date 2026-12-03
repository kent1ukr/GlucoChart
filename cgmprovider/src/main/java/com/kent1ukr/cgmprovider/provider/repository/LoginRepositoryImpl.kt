package com.kent1ukr.cgmprovider.provider.repository

import android.util.Log
import com.kent1ukr.cgmprovider.provider.model.api.request.UserLoginRequest
import com.kent1ukr.cgmprovider.provider.model.api.responce.UserLogin

class LoginRepositoryImpl (private val loginApi: LoginApi): LoginRepository {
    override suspend fun userLogin(login: String, password: String): UserLogin? {
        Log.d("LoginRepositoryImpl", "trying to login $login, ${"*".repeat(password.length)}")
        return loginApi.login(UserLoginRequest(login, password))
    }
}