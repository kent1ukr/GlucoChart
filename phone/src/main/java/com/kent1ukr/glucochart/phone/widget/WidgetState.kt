package com.kent1ukr.glucochart.phone.widget

import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import com.kent1ukr.glucochart.phone.ui.main.bandOf
import java.util.concurrent.TimeUnit

/** How far back the large widget's chart goes; the same span as the app's chart. */
val WIDGET_CHART_SPAN_MILLIS: Long = TimeUnit.HOURS.toMillis(12)

/** What a widget shows; free of Android types so it can be unit-tested. */
sealed interface WidgetState {
    data object SignedOut : WidgetState

    data class SignedIn(
        val patientName: String?,
        val reading: GlucoseReading?,
        val graph: GlucoseGraph?,
        val nowMillis: Long,
    ) : WidgetState {
        val hasData: Boolean get() = reading != null

        /** No reading for 15 min: the signal is lost and the old value must not look current. */
        val stale: Boolean get() = reading?.isStale(nowMillis) ?: false

        private val current: GlucoseReading? get() = reading?.takeUnless { stale }

        /** "7.8", or "--" when there's no current value. */
        val valueText: String get() = current?.formattedValue ?: NO_VALUE

        val trendArrow: String get() = current?.trend?.arrow.orEmpty()

        val unitText: String get() = current?.unit?.label.orEmpty()

        val ageMillis: Long? get() = reading?.ageMillis(nowMillis)

        /** Against the patient's targets; none for an old value or unknown targets. */
        val band: BandKind? get() = current?.let { graph?.bandOf(it) }
    }

    companion object {
        const val NO_VALUE = "--"
    }
}
