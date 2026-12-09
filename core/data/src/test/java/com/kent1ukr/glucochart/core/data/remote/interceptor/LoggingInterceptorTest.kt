package com.kent1ukr.glucochart.core.data.remote.interceptor

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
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
            "Region", "1234ab", "0123456789", "serial-1").forEach { assertFalse(it, masked.contains(it)) }
        // What's needed to debug the API stays readable.
        listOf("\"id\":\"u-1\"", "\"country\":\"NL\"", "\"primaryMethod\":\"phone\"", "\"type\":40066", "\"nickname\":\"\"")
            .forEach { assertTrue(it, masked.contains(it)) }
        assertTrue(masked.contains("\"firstName\":\"***\""))
        assertTrue(masked.contains("\"dateOfBirth\":0"))
    }

    @Test
    fun `patient names in connections are masked, ids and values are not`() {
        val connections = """{"status":0,"data":[{"patientId":"p-1","firstName":"Bob","lastName":"Jones","targetLow":70,""" +
            """"glucoseMeasurement":{"ValueInMgPerDl":124,"Value":6.9}}]}"""
        assertEquals(
            """{"status":0,"data":[{"patientId":"p-1","firstName":"***","lastName":"***","targetLow":70,""" +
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
    fun `other log lines are unchanged`() {
        assertEquals("--> POST https://api.libreview.io/llu/auth/login", maskSensitive("--> POST https://api.libreview.io/llu/auth/login"))
    }
}
