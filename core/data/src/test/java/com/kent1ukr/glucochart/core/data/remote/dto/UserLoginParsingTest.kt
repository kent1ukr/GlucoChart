package com.kent1ukr.glucochart.core.data.remote.dto

import com.kent1ukr.glucochart.core.data.remote.dto.request.UserLoginRequest
import com.kent1ukr.glucochart.core.data.remote.dto.response.UserLogin
import com.kent1ukr.glucochart.core.data.remote.apiJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserLoginParsingTest {

    @Test
    fun `parses successful login and ignores unknown fields`() {
        val json = """
            {
              "status": 0,
              "data": {
                "user": {
                  "id": "abc-123",
                  "email": "user@example.com",
                  "details": {},
                  "programs": {},
                  "practices": {},
                  "devices": {
                    "d1": { "id": "d1", "nickname": "", "sn": "SN1", "type": 1, "uploadDate": 1700000000 }
                  },
                  "someNewField": "added by the API later"
                },
                "messages": { "unread": 0 },
                "notifications": { "unresolved": 0 },
                "authTicket": { "token": "tok", "expires": 1700000000, "duration": 15552000000 },
                "invitations": null,
                "trustedDeviceToken": ""
              }
            }
        """.trimIndent()

        val result = apiJson.decodeFromString<UserLogin>(json)

        assertEquals(0, result.status)
        assertEquals("abc-123", result.data?.user?.id)
        assertEquals("tok", result.data?.authTicket?.token)
        assertEquals("SN1", result.data?.user?.devices?.get("d1")?.sn)
        assertNull(result.data?.redirect)
    }

    @Test
    fun `parses region redirect without crashing`() {
        val json = """{ "status": 0, "data": { "redirect": true, "region": "eu" } }"""

        val result = apiJson.decodeFromString<UserLogin>(json)

        assertTrue(result.data?.redirect == true)
        assertEquals("eu", result.data?.region)
        assertNull(result.data?.authTicket)
    }

    @Test
    fun `encodes login request`() {
        val body = apiJson.encodeToString(UserLoginRequest("a@b.c", "pw"))
        assertEquals("""{"email":"a@b.c","password":"pw"}""", body)
    }

    @Test
    fun `parses the terms-of-use step`() {
        // Shape from the unofficial OpenAPI spec (LoginTerms); a token is returned as well.
        val json = """
            {
              "status": 4,
              "data": {
                "step": { "type": "tou", "componentName": "AcceptDocument", "props": { "reaccept": true } },
                "user": { "id": "abc-123" },
                "authTicket": { "token": "tok", "expires": 1700000000, "duration": 3600000 }
              }
            }
        """.trimIndent()

        val result = apiJson.decodeFromString<UserLogin>(json)

        assertEquals(4, result.status)
        assertEquals("tou", result.data?.step?.type)
        assertEquals("AcceptDocument", result.data?.step?.componentName)
    }
}
