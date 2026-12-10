package com.kent1ukr.glucochart.core.data.repository

import android.util.Log
import com.kent1ukr.glucochart.core.data.remote.LluServer
import com.kent1ukr.glucochart.core.data.remote.api.LoginApi
import com.kent1ukr.glucochart.core.data.remote.dto.response.UserLogin
import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import com.kent1ukr.glucochart.core.domain.model.User
import com.kent1ukr.glucochart.core.data.remote.dto.response.User as UserDto
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

class LoginRepositoryImpl(private val loginApi: LoginApi) : LoginRepository {

    override suspend fun login(credentials: Credentials): LoginResult {
        // No email or password length: Logcat is readable by anyone with adb access.
        Log.d(TAG, "trying to login")
        val request = UserLoginRequest(credentials.email, credentials.password)
        return try {
            when (val result = loginApi.login(request).toResult(region = null)) {
                // Accounts on a regional server are sent there once; a second redirect is an error.
                is LoginResult.RegionRedirect -> if (LluServer.isValidRegion(result.region)) {
                    Log.i(TAG, "Account is on a regional server; signing in there")
                    when (val regional = loginApi.loginInRegion(result.region, request).toResult(result.region)) {
                        is LoginResult.RegionRedirect -> LoginResult.Rejected(null)
                        else -> regional
                    }
                } else {
                    result
                }
                else -> result
            }
        } catch (e: HttpException) {
            LoginResult.Rejected(e.code())
        } catch (e: SerializationException) {
            logUnexpectedResponse(TAG, "Unexpected login response", e)
            LoginResult.Rejected(null)
        } catch (e: IOException) {
            Log.w(TAG, "Login request failed", e)
            LoginResult.NetworkError
        }
    }

    private fun UserLogin?.toResult(region: String?): LoginResult {
        val data = this?.data
        val token = data?.authTicket?.token
        val user = data?.user?.toDomain()
        return when {
            data?.redirect == true && data.region != null -> LoginResult.RegionRedirect(data.region)
            this?.status == LluServer.STATUS_APP_VERSION_TOO_OLD || data?.minimumVersion != null ->
                LoginResult.AppVersionTooOld(data?.minimumVersion)
            this?.status == STATUS_ACTION_REQUIRED -> LoginResult.TermsNotAccepted(data?.step?.type)
            this?.status == 0 && token != null && user != null -> LoginResult.Success(
                user = user,
                token = token,
                expiresAtEpochSeconds = data.authTicket.expires,
                region = region,
            )
            else -> LoginResult.Rejected(this?.status)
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
