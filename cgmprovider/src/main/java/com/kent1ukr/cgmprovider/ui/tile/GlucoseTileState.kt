package com.kent1ukr.cgmprovider.ui.tile

import com.kent1ukr.cgm.core.domain.model.GlucoseGraph
import com.kent1ukr.cgm.core.domain.model.GlucoseReading
import java.util.concurrent.TimeUnit

/** How far back the tile's chart goes; the same span as the app's chart. */
val TILE_CHART_SPAN_MILLIS: Long = TimeUnit.HOURS.toMillis(12)

/** Kept free of Android types so it can be unit-tested. */
sealed interface GlucoseTileState {
    data object SignedOut : GlucoseTileState

    data class Loaded(
        val patientName: String?,
        val reading: GlucoseReading?,
        val graph: GlucoseGraph?,
        val nowMillis: Long,
    ) : GlucoseTileState {
        val stale: Boolean get() = reading?.isStale(nowMillis) ?: true

        /** "7.8 ↗", or "--" when there's no current value (old values must not look current). */
        val valueText: String
            get() = reading?.takeUnless { stale }?.let { listOf(it.formattedValue, it.trend.arrow) }
                ?.filter { it.isNotEmpty() }?.joinToString(" ")
                ?: NO_VALUE

        val unitText: String? get() = reading?.takeUnless { stale }?.unit?.label

        val age: TileAge? get() = reading?.let { TileAge.of(it.ageMillis(nowMillis)) }

        /**
         * The chart bitmap is a tile resource, cached by version: a new version whenever the
         * drawn data changes, so the renderer asks for the new image.
         */
        val resourcesVersion: String
            get() = graph?.let {
                "${it.points.first().timestampMillis}-${it.latest.timestampMillis}-${it.points.size}-${it.targetLowMgDl}-${it.targetHighMgDl}"
            } ?: NO_CHART_VERSION
    }

    companion object {
        const val NO_VALUE = "--"
        const val NO_CHART_VERSION = "none"
    }
}

sealed interface TileAge {
    data object JustNow : TileAge
    data class Minutes(val minutes: Long) : TileAge
    data class Hours(val hours: Long) : TileAge

    companion object {
        fun of(ageMillis: Long): TileAge {
            val minutes = TimeUnit.MILLISECONDS.toMinutes(ageMillis)
            return when {
                minutes < 1 -> JustNow
                minutes < 60 -> Minutes(minutes)
                else -> Hours(minutes / 60)
            }
        }
    }
}
