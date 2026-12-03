package com.kent1ukr.cgmprovider.data.repository

import android.util.Log
import com.kent1ukr.cgmprovider.data.remote.api.LoginApi
import com.kent1ukr.cgmprovider.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.cgmprovider.domain.model.Credentials
import com.kent1ukr.cgmprovider.domain.model.LoginResult
import com.kent1ukr.cgmprovider.domain.model.User
import com.kent1ukr.cgmprovider.data.remote.dto.response.User as UserDto
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class LoginRepositoryImpl(private val loginApi: LoginApi) : LoginRepository {

    override suspend fun login(credentials: Credentials): LoginResult {
        Log.d(TAG, "trying to login ${credentials.email}, ${"*".repeat(credentials.password.length)}")
        return try {
            val response = loginApi.login(UserLoginRequest(credentials.email, credentials.password))
            val data = response?.data
            val token = data?.authTicket?.token
            val user = data?.user?.toDomain()
            when {
                data?.redirect == true && data.region != null -> LoginResult.RegionRedirect(data.region)
                response?.status == 0 && token != null && user != null -> LoginResult.Success(
                    user = user,
                    token = token,
                    expiresAtEpochSeconds = data.authTicket.expires,
                )
                else -> LoginResult.Rejected(response?.status)
            }
        } catch (e: HttpException) {
            LoginResult.Rejected(e.code())
        } catch (e: SerializationException) {
            Log.w(TAG, "Unexpected login response", e)
            LoginResult.Rejected(null)
        } catch (e: IOException) {
            Log.w(TAG, "Login request failed", e)
            LoginResult.NetworkError
        }
    }

    /** Maps the API user; without an id there is nothing to key the stored profile on. */
    private fun UserDto.toDomain(): User? = id?.let {
        User(
            id = it,
            firstName = firstName,
            lastName = lastName,
            email = email,
            country = country,
            uiLanguage = uiLanguage,
            uom = uom,
            dateFormat = dateFormat,
            timeFormat = timeFormat,
            accountType = accountType,
            createdAt = created,
            lastLoginAt = lastLogin,
        )
    }

    private companion object {
        const val TAG = "LoginRepository"
    }
}
