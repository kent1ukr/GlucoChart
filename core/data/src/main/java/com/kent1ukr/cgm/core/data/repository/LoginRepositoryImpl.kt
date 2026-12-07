package com.kent1ukr.cgm.core.data.repository

import android.util.Log
import com.kent1ukr.cgm.core.data.remote.api.LoginApi
import com.kent1ukr.cgm.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.cgm.core.domain.model.Credentials
import com.kent1ukr.cgm.core.domain.model.LoginResult
import com.kent1ukr.cgm.core.domain.model.User
import com.kent1ukr.cgm.core.data.remote.dto.response.User as UserDto
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class LoginRepositoryImpl(private val loginApi: LoginApi) : LoginRepository {

    override suspend fun login(credentials: Credentials): LoginResult {
        // No email or password length: Logcat is readable by anyone with adb access.
        Log.d(TAG, "trying to login")
        return try {
            val response = loginApi.login(UserLoginRequest(credentials.email, credentials.password))
            val data = response?.data
            val token = data?.authTicket?.token
            val user = data?.user?.toDomain()
            when {
                data?.redirect == true && data.region != null -> LoginResult.RegionRedirect(data.region)
                response?.status == STATUS_ACTION_REQUIRED -> LoginResult.TermsNotAccepted(data?.step?.type)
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
        /** The login worked, but a step (e.g. accepting new terms) is needed before data access. */
        const val STATUS_ACTION_REQUIRED = 4
    }
}
