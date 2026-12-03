package com.kent1ukr.cgmprovider.data.remote.interceptor

import com.kent1ukr.cgmprovider.data.remote.apiJson
import com.kent1ukr.cgmprovider.data.remote.dto.request.UserLoginRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoggingInterceptorTest {

    @Test
    fun `password in the login body is masked character by character`() {
        val body = apiJson.encodeToString(UserLoginRequest("a@b.c", "s3cret"))
        assertEquals("""{"email":"a@b.c","password":"******"}""", maskSecrets(body))
    }

    @Test
    fun `quotes and backslashes inside the password don't leak the rest`() {
        val body = apiJson.encodeToString(UserLoginRequest("a@b.c", """p"a\ss"""))
        val masked = maskSecrets(body)
        assertFalse(masked.contains("p\\\"a"))
        assertFalse(masked.contains("ss\""))
        assertTrue(masked.endsWith("\"}"))
    }

    @Test
    fun `tokens in login and connections responses are masked`() {
        val login = """{"status":0,"data":{"authTicket":{"token":"eyJ.abc.def","expires":1,"duration":2},"trustedDeviceToken":"tdt-123"}}"""
        assertEquals(
            """{"status":0,"data":{"authTicket":{"token":"***********","expires":1,"duration":2},"trustedDeviceToken":"*******"}}""",
            maskSecrets(login),
        )
        val connections = """{"status":0,"data":[],"ticket":{"token":"eyJ.xyz","expires":1811873074}}"""
        assertEquals("""{"status":0,"data":[],"ticket":{"token":"*******","expires":1811873074}}""", maskSecrets(connections))
    }

    @Test
    fun `other log lines are unchanged`() {
        val line = """{"status":0,"data":{"user":{"email":"a@b.c","firstName":"Anna"}}}"""
        assertEquals(line, maskSecrets(line))
        assertEquals("--> POST https://api.libreview.io/llu/auth/login", maskSecrets("--> POST https://api.libreview.io/llu/auth/login"))
    }
}
