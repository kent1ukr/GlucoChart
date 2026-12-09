package com.kent1ukr.glucochart.wear.ui.complication

import com.kent1ukr.glucochart.core.domain.model.GlucoseReading

/** Kept free of Android types so it can be unit-tested. */
sealed interface GlucoseComplicationState {
    data object SignedOut : GlucoseComplicationState
    data object NoData : GlucoseComplicationState
    /** Too old to be shown as a current value; only its age is displayed. */
    data class Stale(val reading: GlucoseReading) : GlucoseComplicationState
    data class Current(val reading: GlucoseReading) : GlucoseComplicationState

    companion object {
        fun of(signedIn: Boolean, reading: GlucoseReading?, nowMillis: Long): GlucoseComplicationState = when {
            !signedIn -> SignedOut
            reading == null -> NoData
            reading.isStale(nowMillis) -> Stale(reading)
            else -> Current(reading)
        }
    }
}
