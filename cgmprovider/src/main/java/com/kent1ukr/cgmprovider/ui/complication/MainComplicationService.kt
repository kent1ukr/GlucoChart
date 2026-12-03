package com.kent1ukr.cgmprovider.ui.complication

import android.app.PendingIntent
import android.content.Intent
import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountUpTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.kent1ukr.cgmprovider.R
import com.kent1ukr.cgmprovider.data.repository.GlucoseRepository
import com.kent1ukr.cgmprovider.data.repository.SessionRepository
import com.kent1ukr.cgmprovider.domain.model.GlucoseReading
import com.kent1ukr.cgmprovider.domain.model.GlucoseUnit
import com.kent1ukr.cgmprovider.domain.model.SessionState
import com.kent1ukr.cgmprovider.domain.model.Trend
import com.kent1ukr.cgmprovider.ui.main.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Shows the latest glucose value, trend arrow and its age.
 *
 * The system asks for data every UPDATE_PERIOD_SECONDS (see the manifest) while a watch face shows
 * the complication. Each request returns the cached reading, fetching a new one first if the cached
 * one is more than a minute old.
 */
class MainComplicationService : SuspendingComplicationDataSourceService(), KoinComponent {

    private val sessionRepository: SessionRepository by inject()
    private val glucoseRepository: GlucoseRepository by inject()

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val now = System.currentTimeMillis()
        val sample = GlucoseReading(
            patientId = "preview",
            timestampMillis = now - TimeUnit.MINUTES.toMillis(2),
            valueMgDl = 140.0,
            value = 7.8,
            unit = GlucoseUnit.MMOL_L,
            trend = Trend.RISING,
            isHigh = false,
            isLow = false,
        )
        return build(type, GlucoseComplicationState.Current(sample), withTapAction = false)
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        Log.d(TAG, "onComplicationRequest id=${request.complicationInstanceId} type=${request.complicationType}")
        val signedIn = withTimeoutOrNull(SESSION_TIMEOUT_MILLIS) {
            sessionRepository.state.first { it != SessionState.Unknown }
        } is SessionState.SignedIn

        var reading = if (signedIn) glucoseRepository.latestOnce() else null
        if (signedIn && (reading == null || reading.ageMillis(System.currentTimeMillis()) > REFRESH_AFTER_MILLIS)) {
            // The system expects a quick answer; on timeout the cached value is shown.
            withTimeoutOrNull(REFRESH_TIMEOUT_MILLIS) { glucoseRepository.refresh() }
            reading = glucoseRepository.latestOnce()
        }

        val state = GlucoseComplicationState.of(signedIn, reading, System.currentTimeMillis())
        Log.d(TAG, "onComplicationRequest -> $state")
        return build(request.complicationType, state, withTapAction = true)
    }

    private fun build(
        type: ComplicationType,
        state: GlucoseComplicationState,
        withTapAction: Boolean,
    ): ComplicationData? {
        val content = content(state, longForm = type == ComplicationType.LONG_TEXT)
        val tapAction = if (withTapAction) openAppIntent() else null
        return when (type) {
            ComplicationType.SHORT_TEXT ->
                ShortTextComplicationData.Builder(content.text, content.description)
                    .setTitle(content.title)
                    .setTapAction(tapAction)
                    .build()
            ComplicationType.LONG_TEXT ->
                LongTextComplicationData.Builder(content.text, content.description)
                    .setTitle(content.title)
                    .setTapAction(tapAction)
                    .build()
            else -> NoDataComplicationData()
        }
    }

    private class Content(val text: ComplicationText, val title: ComplicationText?, val description: ComplicationText)

    private fun content(state: GlucoseComplicationState, longForm: Boolean): Content = when (state) {
        GlucoseComplicationState.SignedOut -> Content(
            text = plain(getString(if (longForm) R.string.complication_sign_in_long else R.string.complication_sign_in)),
            title = null,
            description = plain(getString(R.string.complication_sign_in_description)),
        )
        GlucoseComplicationState.NoData -> Content(
            text = plain(getString(R.string.complication_no_value)),
            title = null,
            description = plain(getString(R.string.complication_no_data_description)),
        )
        is GlucoseComplicationState.Stale -> Content(
            text = plain(getString(R.string.complication_no_value)),
            title = age(state.reading),
            description = plain(getString(R.string.complication_stale_description)),
        )
        is GlucoseComplicationState.Current -> Content(
            text = plain(if (longForm) state.reading.longText() else state.reading.shortText()),
            title = age(state.reading),
            description = plain(
                getString(
                    R.string.complication_reading_description,
                    state.reading.formattedValue,
                    state.reading.unit.label,
                    state.reading.trend.description,
                )
            ),
        )
    }

    /**
     * "45s", then "1m", "2m": counts up by itself on the watch face without waking the app. Seconds
     * are only visible while the watch face redraws every second (interactive mode, not ambient).
     */
    private fun age(reading: GlucoseReading): ComplicationText =
        TimeDifferenceComplicationText.Builder(
            TimeDifferenceStyle.SHORT_SINGLE_UNIT,
            CountUpTimeReference(Instant.ofEpochMilli(reading.timestampMillis)),
        )
            .build()

    private fun plain(text: String) = PlainComplicationText.Builder(text).build()

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val TAG = "GlucoseComplication"
        val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(3)
        val REFRESH_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(8)
        val REFRESH_AFTER_MILLIS = TimeUnit.MINUTES.toMillis(1)
    }
}
