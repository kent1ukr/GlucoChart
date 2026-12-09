package com.kent1ukr.glucochart.core.data.remote.dto

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.response.ConnectionsResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.GlucoseMeasurementDto
import com.kent1ukr.glucochart.core.data.remote.dto.response.parseUtcTimestampMillis
import com.kent1ukr.glucochart.core.data.remote.dto.response.toReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class GlucoseMeasurementMapperTest {

    @Test
    fun `parses the connections response from the API docs`() {
        // Trimmed copy of the documented GET /llu/connections response.
        val json = """
            {"status":0,"data":[{"id":"c1","patientId":"p1","firstName":"John","targetLow":70,"targetHigh":130,"uom":1,
              "sensor":{"sn":"x"},"alarmRules":{"c":true},
              "glucoseMeasurement":{"FactoryTimestamp":"5/21/2022 1:38:50 PM","Timestamp":"5/21/2022 3:38:50 PM",
                "type":1,"ValueInMgPerDl":91,"TrendArrow":3,"TrendMessage":null,"MeasurementColor":1,
                "GlucoseUnits":1,"Value":91,"isHigh":false,"isLow":false}}],
             "ticket":{"token":"new-token","expires":1668692358,"duration":15552000000}}
        """.trimIndent()

        val response = apiJson.decodeFromString<ConnectionsResponse>(json)
        val reading = response.data!!.single().glucoseMeasurement!!.toReading("p1")!!

        assertEquals("new-token", response.ticket?.token)
        assertEquals(Instant.parse("2022-05-21T13:38:50Z").toEpochMilli(), reading.timestampMillis)
        assertEquals(91.0, reading.valueMgDl, 0.0)
        assertEquals(GlucoseUnit.MG_DL, reading.unit)
        assertEquals(Trend.STABLE, reading.trend)
        assertEquals("91", reading.formattedValue)
    }

    @Test
    fun `uses FactoryTimestamp as UTC, not the phone-local Timestamp`() {
        assertEquals(
            Instant.parse("2026-12-03T00:05:09Z").toEpochMilli(),
            parseUtcTimestampMillis("12/3/2026 12:05:09 AM"),
        )
        assertNull(parseUtcTimestampMillis("not a date"))
        assertNull(parseUtcTimestampMillis(null))
    }

    @Test
    fun `mmol per litre keeps the API value and one decimal`() {
        val reading = GlucoseMeasurementDto(
            factoryTimestamp = "12/3/2026 4:05:00 PM", valueInMgPerDl = 140.0, glucoseUnits = 0, value = 7.8, trendArrow = 4,
        ).toReading("p")!!
        assertEquals(GlucoseUnit.MMOL_L, reading.unit)
        assertEquals("7.8", reading.formattedValue)
        assertEquals(Trend.RISING, reading.trend)
    }

    @Test
    fun `missing value in unit is derived from mg per dl`() {
        val reading = GlucoseMeasurementDto(
            factoryTimestamp = "12/3/2026 4:05:00 PM", valueInMgPerDl = 180.0, glucoseUnits = 0,
        ).toReading("p")!!
        assertEquals("10.0", reading.formattedValue)
    }

    @Test
    fun `measurement without time or value is ignored`() {
        assertNull(GlucoseMeasurementDto(valueInMgPerDl = 100.0).toReading("p"))
        assertNull(GlucoseMeasurementDto(factoryTimestamp = "12/3/2026 4:05:00 PM").toReading("p"))
    }

    @Test
    fun `trend arrows map from API codes`() {
        assertEquals(
            listOf(Trend.FALLING_FAST, Trend.FALLING, Trend.STABLE, Trend.RISING, Trend.RISING_FAST, Trend.UNKNOWN, Trend.UNKNOWN),
            listOf(1, 2, 3, 4, 5, 0, null).map(Trend::fromApi),
        )
    }
}
