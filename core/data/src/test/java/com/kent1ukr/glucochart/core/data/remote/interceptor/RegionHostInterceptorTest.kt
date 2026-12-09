package com.kent1ukr.glucochart.core.data.remote.interceptor

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegionHostInterceptorTest {

    private var sent: Request? = null

    /** Runs the interceptor and captures the request it passes on; nothing goes to the network. */
    private fun send(sessionRegion: String?, request: Request): Request {
        val capture = Interceptor { chain ->
            sent = chain.request()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("{}".toResponseBody()).build()
        }
        OkHttpClient.Builder()
            .addInterceptor(RegionHostInterceptor { sessionRegion })
            .addInterceptor(capture)
            .build()
            .newCall(request)
            .execute()
            .close()
        return sent!!
    }

    private val connections = Request.Builder().url("https://api.libreview.io/llu/connections").build()

    @Test
    fun `without a region the global server is used`() {
        assertEquals("api.libreview.io", send(null, connections).url.host)
    }

    @Test
    fun `the session's region picks the regional server`() {
        val request = send("eu", connections)
        assertEquals("api-eu.libreview.io", request.url.host)
        assertEquals("/llu/connections", request.url.encodedPath)
    }

    @Test
    fun `a per-request region wins and the header is not sent`() {
        val login = connections.newBuilder().header(RegionHostInterceptor.REGION_HEADER, "us").build()
        val request = send("eu", login)
        assertEquals("api-us.libreview.io", request.url.host)
        assertNull(request.header(RegionHostInterceptor.REGION_HEADER))
    }

    @Test
    fun `an invalid region leaves the host alone`() {
        assertEquals("api.libreview.io", send("evil.example.com", connections).url.host)
        assertEquals("api.libreview.io", send("EU", connections).url.host)
    }
}
