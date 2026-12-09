package com.kent1ukr.glucochart.core.data.remote.dto

import com.kent1ukr.glucochart.core.data.remote.apiJson
import com.kent1ukr.glucochart.core.data.remote.dto.response.LogbookResponse
import com.kent1ukr.glucochart.core.data.remote.dto.response.toLogbookEntry
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.LogbookEntryKind
import com.kent1ukr.glucochart.core.domain.model.Trend
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class LogbookParsingTest {

    // Shape of a real GET /llu/connections/{patientId}/logbook response; ticket replaced. The last
    // entry has made-up type values to check that unknown entries are kept.
    private val json = """
        {"status":0,"data":[
          {"FactoryTimestamp":"12/5/2026 7:33:49 AM","Timestamp":"12/5/2026 8:33:49 AM","type":3,"ValueInMgPerDl":69,
           "TrendArrow":2,"TrendMessage":null,"MeasurementColor":4,"GlucoseUnits":0,"Value":3.8,"isHigh":false,
           "isLow":false,"alarmType":1},
          {"FactoryTimestamp":"12/5/2026 2:09:36 AM","Timestamp":"12/5/2026 3:09:36 AM","type":1,"ValueInMgPerDl":161,
           "TrendArrow":3,"TrendMessage":null,"MeasurementColor":1,"GlucoseUnits":0,"Value":8.9,"isHigh":false,
           "isLow":false},
          {"FactoryTimestamp":"12/4/2026 10:29:34 PM","Timestamp":"12/4/2026 11:29:34 PM","type":3,"ValueInMgPerDl":244,
           "TrendArrow":3,"TrendMessage":null,"MeasurementColor":3,"GlucoseUnits":0,"Value":13.6,"isHigh":false,
           "isLow":false,"alarmType":2},
          {"FactoryTimestamp":"12/4/2026 9:00:00 PM","Timestamp":"12/4/2026 10:00:00 PM","type":3,"ValueInMgPerDl":100,
           "GlucoseUnits":0,"Value":5.6,"isHigh":false,"isLow":false,"alarmType":7},
          {"FactoryTimestamp":"12/4/2026 8:00:00 PM","Timestamp":"12/4/2026 9:00:00 PM","type":9,"ValueInMgPerDl":100,
           "GlucoseUnits":0,"Value":5.6,"isHigh":false,"isLow":false}],
         "ticket":{"token":"t","expires":1,"duration":2}}
    """.trimIndent()

    private val entries = apiJson.decodeFromString<LogbookResponse>(json).data!!.mapNotNull { it.toLogbookEntry("p1") }

    @Test
    fun `type and alarmType tell readings and alarms apart`() {
        assertEquals(
            listOf(
                LogbookEntryKind.LOW_ALARM,
                LogbookEntryKind.READING,
                LogbookEntryKind.HIGH_ALARM,
                LogbookEntryKind.OTHER, // unknown alarm type
                LogbookEntryKind.OTHER, // unknown entry type
            ),
            entries.map { it.kind },
        )
    }

    @Test
    fun `values, units, trend and UTC time are kept`() {
        val low = entries.first().reading
        assertEquals(3.8, low.value, 0.0)
        assertEquals(69.0, low.valueMgDl, 0.0)
        assertEquals(GlucoseUnit.MMOL_L, low.unit)
        assertEquals(Trend.FALLING, low.trend)
        assertEquals(Instant.parse("2026-12-05T07:33:49Z").toEpochMilli(), low.timestampMillis)
        assertEquals("p1", low.patientId)
    }
}
