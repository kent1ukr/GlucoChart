package com.kent1ukr.glucochart.core.data.remote.interceptor

import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class GlobalHeadersInterceptorTest {

    private val server = MockWebServer()
    private var token: String? = null
    private var accountId: String? = null
    private val client = OkHttpClient.Builder()
        .addInterceptor(GlobalHeadersInterceptor({ token }, { accountId }))
        .build()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.close()

    private fun send(noAuth: Boolean = false) = server.run {
        enqueue(MockResponse(code = 200))
        val request = Request.Builder().url(url("/llu/connections"))
            .apply { if (noAuth) header("No-Auth", "true") }
            .build()
        client.newCall(request).execute().close()
        takeRequest()
    }

    @Test
    fun `adds bearer token when signed in`() {
        token = "abc"
        assertEquals("Bearer abc", send().headers["Authorization"])
    }

    @Test
    fun `no token means no Authorization header`() {
        token = null
        assertNull(send().headers["Authorization"])
    }

    @Test
    fun `No-Auth requests are sent without token and without the marker header`() {
        token = "abc"
        val recorded = send(noAuth = true)
        assertNull(recorded.headers["Authorization"])
        assertNull(recorded.headers["No-Auth"])
    }

    @Test
    fun `token changes apply to the next request`() {
        token = "first"
        assertEquals("Bearer first", send().headers["Authorization"])
        token = null // signed out
        assertNull(send().headers["Authorization"])
    }

    @Test
    fun `Account-Id goes with the token only`() {
        token = "abc"
        accountId = "hash"
        assertEquals("hash", send().headers["Account-Id"])
        assertNull(send(noAuth = true).headers["Account-Id"])
        token = null
        assertNull(send().headers["Account-Id"])
    }

    @Test
    fun `static API headers are present`() {
        val headers = send().headers
        assertEquals("llu.android", headers["product"])
        assertEquals("application/json", headers["Accept"])
    }
}
