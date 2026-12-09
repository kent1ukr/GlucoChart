package com.kent1ukr.glucochart.core.testing

import com.kent1ukr.glucochart.core.domain.model.SignOutReason
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertSink
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.alert.SignalLossCause
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading

class FakeAlertSink : GlucoseAlertSink {
    val alerts = mutableListOf<Pair<GlucoseAlertType, GlucoseReading>>()
    val signalLosses = mutableListOf<SignalLossCause>()
    var restores = 0
    var clears = 0
    val signOuts = mutableListOf<SignOutReason>()
    var signOutClears = 0
    override fun alert(type: GlucoseAlertType, reading: GlucoseReading) { alerts += type to reading }
    override fun signalLost(cause: SignalLossCause) { signalLosses += cause }
    override fun signalRestored() { restores++ }
    override fun clearAll() { clears++ }
    override fun signedOut(reason: SignOutReason) { signOuts += reason }
    override fun clearSignedOut() { signOutClears++ }
}
