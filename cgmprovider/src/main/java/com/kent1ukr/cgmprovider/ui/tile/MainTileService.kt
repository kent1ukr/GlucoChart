package com.kent1ukr.cgmprovider.ui.tile

import android.content.Context
import android.util.Log
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.DeviceParametersBuilders.DeviceParameters
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.ResourceBuilders.Resources
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.kent1ukr.cgm.core.data.repository.GlucoseRepository
import com.kent1ukr.cgm.core.data.repository.PatientRepository
import com.kent1ukr.cgm.core.data.repository.SessionRepository
import com.kent1ukr.cgm.core.domain.model.SessionState
import com.kent1ukr.cgmprovider.R
import com.kent1ukr.cgmprovider.ui.main.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * The selected patient's latest value and chart. Reads only stored data: the refresh service
 * fetches every minute and asks for a tile update afterwards.
 */
class MainTileService : TileService(), KoinComponent {

    private val sessionRepository: SessionRepository by inject()
    private val glucoseRepository: GlucoseRepository by inject()
    private val patientRepository: PatientRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onTileRequest(requestParams: RequestBuilders.TileRequest): ListenableFuture<TileBuilders.Tile> =
        future {
            val state = loadState()
            Log.d(TAG, "onTileRequest -> ${state.describe()}")
            tile(this, requestParams.deviceConfiguration, state)
        }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest): ListenableFuture<Resources> =
        future { resources(requestParams.deviceConfiguration, requestParams.version, loadState()) }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun loadState(): GlucoseTileState {
        val signedIn = withTimeoutOrNull(SESSION_TIMEOUT_MILLIS) {
            sessionRepository.state.first { it != SessionState.Unknown }
        } is SessionState.SignedIn
        if (!signedIn) return GlucoseTileState.SignedOut
        val now = System.currentTimeMillis()
        return GlucoseTileState.Loaded(
            patientName = patientRepository.selected.first()?.displayName,
            reading = glucoseRepository.latestOnce(),
            graph = glucoseRepository.storedGraph(sinceMillis = now - TILE_CHART_SPAN_MILLIS),
            nowMillis = now,
        )
    }

    private fun <T : Any> future(block: suspend () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        scope.launch {
            try {
                future.set(block())
            } catch (e: CancellationException) {
                future.cancel(false)
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Tile request failed", e)
                future.setException(e)
            }
        }
        return future
    }

    private companion object {
        const val TAG = "GlucoseTile"
        val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(3)
    }
}

private const val CHART_RESOURCE_ID = "chart"
private const val OPEN_APP_ID = "open_app"
/** A fallback for the "x min ago" text if the refresh service isn't running. */
private val FRESHNESS_MILLIS = TimeUnit.MINUTES.toMillis(5)

private fun GlucoseTileState.describe() = when (this) {
    GlucoseTileState.SignedOut -> "SignedOut"
    is GlucoseTileState.Loaded -> "Loaded(value=$valueText, points=${graph?.points?.size ?: 0}, version=$resourcesVersion)"
}

private class ChartSize(val widthDp: Float, val heightDp: Float)

private fun chartSize(device: DeviceParameters) =
    ChartSize(widthDp = device.screenWidthDp * 0.72f, heightDp = device.screenHeightDp * 0.3f)

internal fun tile(context: Context, device: DeviceParameters, state: GlucoseTileState): TileBuilders.Tile {
    val version = (state as? GlucoseTileState.Loaded)?.resourcesVersion ?: GlucoseTileState.NO_CHART_VERSION
    return TileBuilders.Tile.Builder()
        .setResourcesVersion(version)
        .setFreshnessIntervalMillis(FRESHNESS_MILLIS)
        .setTileTimeline(
            TimelineBuilders.Timeline.fromLayoutElement(
                materialScope(context, device) {
                    primaryLayout(
                        titleSlot = { title(state) },
                        mainSlot = { content(state, device) },
                        onClick = openApp(context),
                    )
                }
            )
        )
        .build()
}

internal fun resources(device: DeviceParameters, version: String, state: GlucoseTileState): Resources {
    val builder = Resources.Builder().setVersion(version)
    val graph = (state as? GlucoseTileState.Loaded)?.graph ?: return builder.build()
    val size = chartSize(device)
    val density = device.screenDensity
    val widthPx = (size.widthDp * density).toInt()
    val heightPx = (size.heightDp * density).toInt()
    val png = renderTileChart(graph, widthPx, heightPx, density, ZoneId.systemDefault())
    return builder.addIdToImageMapping(
        CHART_RESOURCE_ID,
        ResourceBuilders.ImageResource.Builder()
            .setInlineResource(
                ResourceBuilders.InlineImageResource.Builder()
                    .setData(png)
                    .setWidthPx(widthPx)
                    .setHeightPx(heightPx)
                    // UNDEFINED means encoded image data (PNG), decoded by the renderer.
                    .setFormat(ResourceBuilders.IMAGE_FORMAT_UNDEFINED)
                    .build()
            )
            .build(),
    ).build()
}

private fun MaterialScope.title(state: GlucoseTileState): LayoutElementBuilders.LayoutElement {
    val name = (state as? GlucoseTileState.Loaded)?.patientName ?: context.getString(R.string.tile_label)
    return text(name.layoutString)
}

private fun MaterialScope.content(state: GlucoseTileState, device: DeviceParameters): LayoutElementBuilders.LayoutElement {
    val column = LayoutElementBuilders.Column.Builder()
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
    when (state) {
        GlucoseTileState.SignedOut -> column.addContent(
            text(context.getString(R.string.tile_sign_in).layoutString, typography = Typography.BODY_MEDIUM, maxLines = 2)
        )
        is GlucoseTileState.Loaded -> {
            column.addContent(
                text(
                    state.valueText.layoutString,
                    typography = Typography.DISPLAY_SMALL,
                    color = if (state.stale) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                )
            )
            val details = listOfNotNull(state.unitText, state.age?.let { ageText(context, it) }).joinToString(" · ")
            column.addContent(
                text(
                    details.ifEmpty { context.getString(R.string.tile_no_data) }.layoutString,
                    typography = Typography.BODY_SMALL,
                    color = colorScheme.onSurfaceVariant,
                )
            )
            if (state.graph != null) {
                val size = chartSize(device)
                column.addContent(LayoutElementBuilders.Spacer.Builder().setHeight(dp(4f)).build())
                column.addContent(
                    LayoutElementBuilders.Image.Builder()
                        .setResourceId(CHART_RESOURCE_ID)
                        .setWidth(dp(size.widthDp))
                        .setHeight(dp(size.heightDp))
                        .build()
                )
            }
        }
    }
    return column.build()
}

private fun ageText(context: Context, age: TileAge): String = when (age) {
    TileAge.JustNow -> context.getString(R.string.tile_age_now)
    is TileAge.Minutes -> context.getString(R.string.tile_age_minutes, age.minutes)
    is TileAge.Hours -> context.getString(R.string.tile_age_hours, age.hours)
}

private fun openApp(context: Context): ModifiersBuilders.Clickable =
    ModifiersBuilders.Clickable.Builder()
        .setId(OPEN_APP_ID)
        .setOnClick(
            ActionBuilders.LaunchAction.Builder()
                .setAndroidActivity(
                    ActionBuilders.AndroidActivity.Builder()
                        .setPackageName(context.packageName)
                        .setClassName(MainActivity::class.java.name)
                        .build()
                )
                .build()
        )
        .build()
