package com.kent1ukr.glucochart.core.data.remote.dto

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.response.GraphResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.toReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class GraphResponseParsingTest {

    // Shape of a real GET /llu/connections/{patientId}/graph response; ids, names and token replaced.
    private val json = """
        {"status":0,"data":{
          "connection":{"id":"c1","patientId":"p1","firstName":"Anna","targetLow":70,"targetHigh":180,"uom":0,
            "alarmRules":{"h":{"on":true,"th":240,"thmm":13.3}},
            "glucoseMeasurement":{"FactoryTimestamp":"12/3/2026 8:37:26 PM","Timestamp":"12/3/2026 9:37:26 PM","type":1,
              "ValueInMgPerDl":173,"TrendArrow":3,"TrendMessage":null,"MeasurementColor":1,"GlucoseUnits":0,"Value":9.6,
              "isHigh":false,"isLow":false}},
          "activeSensors":[{"sensor":{"sn":"x"}}],
          "graphData":[
            {"FactoryTimestamp":"12/3/2026 8:03:27 PM","Timestamp":"12/3/2026 9:03:27 PM","type":0,"ValueInMgPerDl":152,
             "MeasurementColor":1,"GlucoseUnits":0,"Value":8.4,"isHigh":false,"isLow":false},
            {"FactoryTimestamp":"12/3/2026 8:18:27 PM","Timestamp":"12/3/2026 9:18:27 PM","type":0,"ValueInMgPerDl":160,
             "MeasurementColor":1,"GlucoseUnits":0,"Value":8.9,"isHigh":false,"isLow":false}]},
         "ticket":{"token":"t","expires":1,"duration":2}}
    """.trimIndent()

    @Test
    fun `parses graph history and the latest measurement`() {
        val response = apiJson.decodeFromString<GraphResponse>(json)
        val history = response.data!!.graphData!!.mapNotNull { it.toReading("p1") }
        val latest = response.data.connection!!.glucoseMeasurement!!.toReading("p1")!!

        assertEquals(listOf(8.4, 8.9), history.map { it.value })
        assertEquals(9.6, latest.value, 0.0)
        assertEquals(GlucoseUnit.MMOL_L, latest.unit)
        assertEquals("p1", response.data.connection.patientId)
        assertEquals(70.0, response.data.connection.targetLow!!, 0.0)
        assertEquals(180.0, response.data.connection.targetHigh!!, 0.0)
    }
}
