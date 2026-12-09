package com.kent1ukr.glucochart.wear.ui.complication

import com.kent1ukr.glucochart.core.domain.model.longText
import com.kent1ukr.glucochart.core.domain.model.shortText
import android.app.PendingIntent
import android.graphics.drawable.Icon
import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationText
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.CountUpTimeReference
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.MonochromaticImage
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.data.TimeDifferenceComplicationText
import androidx.wear.watchface.complications.data.TimeDifferenceStyle
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.kent1ukr.glucochart.wear.R
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.GlucoseUnit
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.domain.model.Trend
import com.kent1ukr.glucochart.core.android.notification.openAppIntent as launcherIntent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.kent1ukr.glucochart.core.presentation.sync.RefreshLoopStatus
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Instant
import java.util.concurrent.TimeUnit

class MainComplicationService : SuspendingComplicationDataSourceService(), KoinComponent {

    private val sessionRepository: SessionRepository by inject()
    private val glucoseRepository: GlucoseRepository by inject()
    private val refreshLoop: RefreshLoopStatus by inject()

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
        val age = reading?.ageMillis(System.currentTimeMillis())
        if (complicationFetches(signedIn, age, refreshLoop.isRunning)) {
            // The system expects a quick answer; on timeout the cached value is shown.
            withTimeoutOrNull(REFRESH_TIMEOUT_MILLIS) { glucoseRepository.refresh() }
            reading = glucoseRepository.latestOnce()
        }

        val state = GlucoseComplicationState.of(signedIn, reading, System.currentTimeMillis())
        Log.d(TAG, "onComplicationRequest -> ${state.describe(System.currentTimeMillis())}")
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
                    .setMonochromaticImage(appIcon())
                    .setTapAction(tapAction)
                    .build()
            ComplicationType.LONG_TEXT ->
                LongTextComplicationData.Builder(content.text, content.description)
                    .setTitle(content.title)
                    .setMonochromaticImage(appIcon())
                    .setTapAction(tapAction)
                    .build()
            else -> NoDataComplicationData()
        }
    }

    /** The app icon in one colour; the watch face tints it to match its own colours. */
    private fun appIcon(): MonochromaticImage =
        MonochromaticImage.Builder(Icon.createWithResource(this, R.drawable.ic_complication)).build()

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

    private fun age(reading: GlucoseReading): ComplicationText =
        TimeDifferenceComplicationText.Builder(
            TimeDifferenceStyle.SHORT_SINGLE_UNIT,
            CountUpTimeReference(Instant.ofEpochMilli(reading.timestampMillis)),
        )
            .build()

    private fun plain(text: String) = PlainComplicationText.Builder(text).build()

    // The launcher intent, like the notifications: it brings back the app if it is still running.
    // An intent for the activity itself would open a second copy on top of it.
    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        launcherIntent(this),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private companion object {
        const val TAG = "GlucoseComplication"
        val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(3)
        val REFRESH_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(8)
    }
}

/**
 * Whether a complication request fetches by itself. The refresh loop fetches every minute and asks
 * for a complication update after each round, so a fetch here would only add requests (two per
 * round offline, against the loop's backoff). It is the fallback for when the loop isn't running,
 * e.g. when its start was refused in the background.
 */
internal fun complicationFetches(signedIn: Boolean, readingAgeMillis: Long?, loopRunning: Boolean): Boolean =
    signedIn && !loopRunning && (readingAgeMillis == null || readingAgeMillis > COMPLICATION_REFRESH_AFTER_MILLIS)

/** A stored reading younger than this is shown without a fetch. */
internal val COMPLICATION_REFRESH_AFTER_MILLIS = TimeUnit.MINUTES.toMillis(1)

