package com.kent1ukr.glucochart.core.data.repository

import com.kent1ukr.glucochart.core.data.remote.api.LoginApi
import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.glucochart.core.data.remote.dto.response.AuthTicket
import com.kent1ukr.glucochart.core.data.remote.dto.response.Data
import com.kent1ukr.glucochart.core.data.remote.dto.response.LoginStep
import com.kent1ukr.glucochart.core.data.remote.dto.response.User
import com.kent1ukr.glucochart.core.data.remote.dto.response.UserLogin
import com.kent1ukr.glucochart.core.domain.model.Credentials
import com.kent1ukr.glucochart.core.domain.model.LoginResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginRepositoryImplTest {

    private val regionalCalls = mutableListOf<String>()

    private fun repo(response: UserLogin, regional: (String) -> UserLogin? = { error("no regional login expected") }) =
        LoginRepositoryImpl(object : LoginApi {
            override suspend fun login(credentials: UserLoginRequest) = response
            override suspend fun loginInRegion(region: String, credentials: UserLoginRequest): UserLogin? {
                regionalCalls += region
                return regional(region)
            }
        })

    private val signedIn get() = UserLogin(status = 0, data = Data(user = User(id = "u1"), authTicket = ticket))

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
        assertEquals(LoginResult.Rejected(2), repo(UserLogin(status = 2)).login(credentials))
    }

    @Test
    fun `a region redirect signs in again on the regional server and remembers the region`() = runTest {
        val result = repo(UserLogin(status = 0, data = Data(redirect = true, region = "eu"))) { signedIn }.login(credentials)
        assertEquals(listOf("eu"), regionalCalls)
        assertEquals("eu", (result as LoginResult.Success).region)
    }

    @Test
    fun `a sign-in on the global server has no region`() = runTest {
        assertEquals(null, (repo(signedIn).login(credentials) as LoginResult.Success).region)
    }

    @Test
    fun `an invalid region is not followed`() = runTest {
        val redirect = UserLogin(status = 0, data = Data(redirect = true, region = "evil.example.com/"))
        assertEquals(LoginResult.RegionRedirect("evil.example.com/"), repo(redirect).login(credentials))
        assertEquals(emptyList<String>(), regionalCalls)
    }

    @Test
    fun `a second redirect from the regional server is rejected`() = runTest {
        val redirect = UserLogin(status = 0, data = Data(redirect = true, region = "eu"))
        assertEquals(LoginResult.Rejected(null), repo(redirect) { redirect }.login(credentials))
    }

    @Test
    fun `the regional server's answer is passed on`() = runTest {
        val redirect = UserLogin(status = 0, data = Data(redirect = true, region = "us"))
        assertEquals(LoginResult.Rejected(2), repo(redirect) { UserLogin(status = 2) }.login(credentials))
    }

    @Test
    fun `status 920 means the app version is too old`() = runTest {
        val response = UserLogin(status = 920, data = Data(minimumVersion = "4.17.0"))
        assertEquals(LoginResult.AppVersionTooOld("4.17.0"), repo(response).login(credentials))
        assertEquals(LoginResult.AppVersionTooOld(null), repo(UserLogin(status = 920)).login(credentials))
    }

    @Test
    fun `a minimum version with another status also means too old`() = runTest {
        assertEquals(
            LoginResult.AppVersionTooOld("5.0.0"),
            repo(UserLogin(status = 1, data = Data(minimumVersion = "5.0.0"))).login(credentials),
        )
    }
}
