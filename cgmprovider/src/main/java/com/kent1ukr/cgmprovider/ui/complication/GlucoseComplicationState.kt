package com.kent1ukr.cgmprovider.ui.complication

import com.kent1ukr.cgmprovider.domain.model.GlucoseReading

/** What the complication shows; kept free of Android types so it can be unit-tested. */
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

/** "7.8↗" — fits a short-text complication. */
fun GlucoseReading.shortText(): String = formattedValue + trend.arrow

/** "7.8 ↗ mmol/L" */
fun GlucoseReading.longText(): String =
    listOf(formattedValue, trend.arrow, unit.label).filter { it.isNotEmpty() }.joinToString(" ")
