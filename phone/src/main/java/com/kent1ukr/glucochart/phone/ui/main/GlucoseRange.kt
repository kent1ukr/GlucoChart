package com.kent1ukr.glucochart.phone.ui.main

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Where [reading] sits against the patient's target range; null when the targets are unknown. */
fun GlucoseGraph.bandOf(reading: GlucoseReading = latest): BandKind? {
    val low = targetLowMgDl ?: return null
    val high = targetHighMgDl ?: return null
    return when {
        reading.valueMgDl < low -> BandKind.BELOW_TARGET
        reading.valueMgDl > high -> BandKind.ABOVE_TARGET
        else -> BandKind.IN_TARGET
    }
}

/** The chart's time span in whole hours (at least 1), for its spoken description. */
fun GlucoseGraph.spanHours(): Int {
    val span = latest.timestampMillis - points.first().timestampMillis
    return (span.toDouble() / TimeUnit.HOURS.toMillis(1)).roundToInt().coerceAtLeast(1)
}
