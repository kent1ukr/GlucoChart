package com.kent1ukr.cgm.core.testing

import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.cgm.core.domain.alert.GlucoseAlertType
import com.kent1ukr.cgm.core.domain.model.GlucoseReading

class FakeAlertSink : GlucoseAlertSink {
    val alerts = mutableListOf<Pair<GlucoseAlertType, GlucoseReading>>()
    var clears = 0
    override fun alert(type: GlucoseAlertType, reading: GlucoseReading) { alerts += type to reading }
    override fun clearAll() { clears++ }
}
