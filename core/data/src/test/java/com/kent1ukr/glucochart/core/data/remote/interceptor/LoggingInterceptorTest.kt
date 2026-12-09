package com.kent1ukr.glucochart.core.data.remote.interceptor

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoggingInterceptorTest {

    @Test
    fun `password in the login body is masked character by character`() {
        val body = apiJson.encodeToString(UserLoginRequest("a@b.c", "s3cret"))
        assertEquals("""{"email":"***","password":"******"}""", maskSensitive(body))
    }

    @Test
    fun `quotes and backslashes inside the password don't leak the rest`() {
        val body = apiJson.encodeToString(UserLoginRequest("a@b.c", """p"a\ss"""))
        val masked = maskSensitive(body)
        assertFalse(masked.contains("p\\\"a"))
        assertFalse(masked.contains("ss\""))
        assertTrue(masked.endsWith("\"}"))
    }

    @Test
    fun `tokens in login and connections responses are masked`() {
        val login = """{"status":0,"data":{"authTicket":{"token":"eyJ.abc.def","expires":1,"duration":2},"trustedDeviceToken":"tdt-123"}}"""
        assertEquals(
            """{"status":0,"data":{"authTicket":{"token":"***********","expires":1,"duration":2},"trustedDeviceToken":"*******"}}""",
            maskSensitive(login),
        )
        val connections = """{"status":0,"data":[],"ticket":{"token":"eyJ.xyz","expires":1811873074}}"""
        assertEquals("""{"status":0,"data":[],"ticket":{"token":"*******","expires":1811873074}}""", maskSensitive(connections))
    }

    @Test
    fun `personal data in the login response is masked`() {
        val login = """{"status":0,"data":{"user":{"id":"u-1","firstName":"Anna","lastName":"Smith","email":"anna@example.com",""" +
            """"country":"NL","dateOfBirth":618019200,"twoFactor":{"primaryMethod":"phone","primaryValue":"+31 600000000",""" +
            """"secondaryMethod":"email","secondaryValue":"anna@example.com"},"practices":{"p1":{"id":"p1","name":"Clinic",""" +
            """"address1":"Street 1","city":"Town","state":"Region","zip":"1234ab","phoneNumber":"0123456789"}},""" +
            """"devices":{"d1":{"id":"d1","nickname":"","sn":"serial-1","type":40066}}}}}"""
        val masked = maskSensitive(login)
        listOf("Anna", "Smith", "anna@example.com", "618019200", "+31 600000000", "Clinic", "Street 1", "Town",
            "Region", "1234ab", "0123456789", "serial-1", "u-1").forEach { assertFalse(it, masked.contains(it)) }
        // What's needed to debug the API stays readable.
        listOf("\"id\":\"***\"", "\"country\":\"NL\"", "\"primaryMethod\":\"phone\"", "\"type\":40066", "\"nickname\":\"\"")
            .forEach { assertTrue(it, masked.contains(it)) }
        assertTrue(masked.contains("\"firstName\":\"***\""))
        assertTrue(masked.contains("\"dateOfBirth\":0"))
    }

    @Test
    fun `patient names and ids in connections are masked, values are not`() {
        val connections = """{"status":0,"data":[{"patientId":"p-1","firstName":"Bob","lastName":"Jones","targetLow":70,""" +
            """"glucoseMeasurement":{"ValueInMgPerDl":124,"Value":6.9}}]}"""
        assertEquals(
            """{"status":0,"data":[{"patientId":"***","firstName":"***","lastName":"***","targetLow":70,""" +
                """"glucoseMeasurement":{"ValueInMgPerDl":124,"Value":6.9}}]}""",
            maskSensitive(connections),
        )
    }

    @Test
    fun `a key that only ends like a personal key is not masked`() {
        val line = """{"username":"x","firstNameHint":"y","sensor":{"sn":"z"}}"""
        assertEquals("""{"username":"x","firstNameHint":"y","sensor":{"sn":"***"}}""", maskSensitive(line))
    }

    @Test
    fun `connection, sensor and device ids are masked, an empty one stays empty`() {
        val line = """{"id":"c-1","patientId":"p-1","sensor":{"deviceId":"","sn":"s-1"},"activeSensors":""" +
            """[{"device":{"did":"d-1","dtid":40068}}],"deviceId":"d-2"}"""
        assertEquals(
            """{"id":"***","patientId":"***","sensor":{"deviceId":"","sn":"***"},"activeSensors":""" +
                """[{"device":{"did":"***","dtid":40068}}],"deviceId":"***"}""",
            maskSensitive(line),
        )
    }

    @Test
    fun `practices and devices keyed by their ids don't show the ids`() {
        val practice = "0a1b2c3d-0000-1111-2222-333344445555"
        val device = "9F8E7D6C-0000-1111-2222-333344445555"
        val line = """{"practices":{"$practice":{"id":"$practice"}},"devices":{ "$device" :{"id":"$device"}}}"""
        assertEquals(
            """{"practices":{"***":{"id":"***"}},"devices":{ "***" :{"id":"***"}}}""",
            maskSensitive(line),
        )
    }

    @Test
    fun `the patient id in a request or response line is masked`() {
        assertEquals(
            "--> GET https://api-eu.libreview.io/llu/connections/***/graph",
            maskSensitive("--> GET https://api-eu.libreview.io/llu/connections/0a1b2c3d-0000-1111-2222-333344445555/graph"),
        )
        assertEquals(
            "<-- 200 https://api-eu.libreview.io/llu/connections/***/graph (120ms)",
            maskSensitive("<-- 200 https://api-eu.libreview.io/llu/connections/p-1/graph (120ms)"),
        )
        assertEquals("--> GET https://api.libreview.io/llu/connections", maskSensitive("--> GET https://api.libreview.io/llu/connections"))
    }

    @Test
    fun `a logged graph request and response show no ids, token or account id`() {
        val patientId = "0a1b2c3d-0000-1111-2222-333344445555"
        val accountId = "f".repeat(64)
        val lines = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(httpLoggingInterceptor(HttpLoggingInterceptor.Level.BODY) { lines += it })
            .build()
        MockWebServer().use { server ->
            server.start()
            server.enqueue(
                MockResponse(
                    code = 200,
                    body = """{"status":0,"data":{"connection":{"id":"c-9","patientId":"$patientId",""" +
                        """"sensor":{"deviceId":"d-7","sn":"s-5"}}}}""",
                ),
            )
            val request = Request.Builder().url(server.url("/llu/connections/$patientId/graph"))
                .header("Authorization", "Bearer secret-token")
                .header("Account-Id", accountId)
                .build()
            client.newCall(request).execute().use { it.body.string() }
        }
        val log = lines.joinToString("\n")
        listOf(patientId, accountId, "secret-token", "c-9", "d-7", "s-5").forEach { assertFalse(it, log.contains(it)) }
        assertTrue(log, log.contains("/llu/connections/***/graph"))
        assertTrue(log, log.contains("Account-Id: ██"))
    }

    @Test
    fun `other log lines are unchanged`() {
        assertEquals("--> POST https://api.libreview.io/llu/auth/login", maskSensitive("--> POST https://api.libreview.io/llu/auth/login"))
    }
}
