package com.kent1ukr.cgmprovider.domain.model

/** Oldest first. The last point is the latest known measurement, shown above the chart too. */
data class GlucoseGraph(
    val points: List<GlucoseReading>,
    val targetLowMgDl: Double? = null,
    val targetHighMgDl: Double? = null,
) {
    init {
        require(points.isNotEmpty())
    }

    val latest: GlucoseReading get() = points.last()
}
