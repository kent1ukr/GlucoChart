package com.kent1ukr.glucochart.core.data.remote.dto

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectionsParsingTest {

    @Test
    fun `a list of connections is parsed`() {
        val response = apiJson.decodeFromString<ConnectionsResponse>(
            """{"status":0,"data":[{"patientId":"p1","firstName":"Anna"}]}"""
        )
        assertEquals("p1", response.data?.single()?.patientId)
    }

    @Test
    fun `an error object in place of the list keeps the status readable`() {
        val response = apiJson.decodeFromString<ConnectionsResponse>(
            """{"status":920,"data":{"minimumVersion":"4.17.0"}}"""
        )
        assertEquals(920, response.status)
        assertNull(response.data)
    }

    @Test
    fun `missing or null data is null`() {
        assertNull(apiJson.decodeFromString<ConnectionsResponse>("""{"status":0}""").data)
        assertNull(apiJson.decodeFromString<ConnectionsResponse>("""{"status":0,"data":null}""").data)
    }
}
