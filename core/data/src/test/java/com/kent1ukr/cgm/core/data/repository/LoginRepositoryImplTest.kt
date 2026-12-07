package com.kent1ukr.cgm.core.data.repository

import com.kent1ukr.cgm.core.data.remote.api.LoginApi
import com.kent1ukr.cgm.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.cgm.core.data.remote.dto.response.AuthTicket
import com.kent1ukr.cgm.core.data.remote.dto.response.Data
import com.kent1ukr.cgm.core.data.remote.dto.response.LoginStep
import com.kent1ukr.cgm.core.data.remote.dto.response.User
import com.kent1ukr.cgm.core.data.remote.dto.response.UserLogin
import com.kent1ukr.cgm.core.domain.model.Credentials
import com.kent1ukr.cgm.core.domain.model.LoginResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRepositoryImplTest {

    private fun repo(response: UserLogin) = LoginRepositoryImpl(object : LoginApi {
        override suspend fun login(credentials: UserLoginRequest) = response
    })

    private val credentials = Credentials("a@b.c", "pw")
    private val ticket = AuthTicket(token = "tok", expires = 1)

    @Test
    fun `status 4 with a terms step means the terms must be accepted first`() = runTest {
        // A token comes back too, but it isn't used: data access needs the terms accepted.
        val response = UserLogin(
            status = 4,
            data = Data(step = LoginStep(type = "tou"), user = User(id = "u1"), authTicket = ticket),
        )
        assertEquals(LoginResult.TermsNotAccepted("tou"), repo(response).login(credentials))
    }

    @Test
    fun `status 4 without a step is still reported as terms`() = runTest {
        assertEquals(LoginResult.TermsNotAccepted(null), repo(UserLogin(status = 4)).login(credentials))
    }

    @Test
    fun `other outcomes are unchanged`() = runTest {
        assertTrue(repo(UserLogin(status = 0, data = Data(user = User(id = "u1"), authTicket = ticket))).login(credentials) is LoginResult.Success)
        assertEquals(LoginResult.RegionRedirect("eu"), repo(UserLogin(status = 0, data = Data(redirect = true, region = "eu"))).login(credentials))
        assertEquals(LoginResult.Rejected(2), repo(UserLogin(status = 2)).login(credentials))
    }
}
