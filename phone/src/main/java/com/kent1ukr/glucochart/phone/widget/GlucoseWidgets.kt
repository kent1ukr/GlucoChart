package com.kent1ukr.glucochart.phone.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kent1ukr.glucochart.core.android.chart.ChartBitmapColors
import com.kent1ukr.glucochart.core.android.chart.renderChartBitmap
import com.kent1ukr.glucochart.core.android.text.ReadingAge
import com.kent1ukr.glucochart.core.android.text.text
import com.kent1ukr.glucochart.core.data.repository.GlucoseRepository
import com.kent1ukr.glucochart.core.data.repository.PatientRepository
import com.kent1ukr.glucochart.core.data.repository.SessionRepository
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.domain.model.SessionState
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import com.kent1ukr.glucochart.core.ui.chart.GlucoseRangeColors
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.ui.MainActivity
import com.kent1ukr.glucochart.phone.ui.theme.DarkColors
import com.kent1ukr.glucochart.phone.ui.theme.LightColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** The app's own palette (D4), switching with the system's day and night (D5). */
private val WidgetColors = ColorProviders(light = LightColors, dark = DarkColors)

/** Reads what the widgets show from the stored data; the refresh service keeps it current. */
internal object WidgetData : KoinComponent {
    private val refreshCount = MutableStateFlow(0L)

    /**
     * Counts the refresh requests. A running widget session doesn't call `provideGlance` again on
     * `updateAll`, so the widgets watch this to reload their data.
     */
    val refreshes: StateFlow<Long> = refreshCount.asStateFlow()

    fun refreshed() {
        refreshCount.update { it + 1 }
    }

    private val sessionRepository: SessionRepository by inject()
    private val glucoseRepository: GlucoseRepository by inject()
    private val patientRepository: PatientRepository by inject()

    suspend fun load(withGraph: Boolean): WidgetState {
        // Right after a process start the stored session is still being read.
        val session = withTimeoutOrNull(SESSION_TIMEOUT_MILLIS) {
            sessionRepository.state.first { it != SessionState.Unknown }
        }
        if (session !is SessionState.SignedIn) return WidgetState.SignedOut
        val now = System.currentTimeMillis()
        return WidgetState.SignedIn(
            patientName = patientRepository.selected.first()?.displayName,
            reading = glucoseRepository.latestOnce(),
            graph = if (withGraph) glucoseRepository.storedGraph(sinceMillis = now - WIDGET_CHART_SPAN_MILLIS) else null,
            nowMillis = now,
        )
    }

    private val SESSION_TIMEOUT_MILLIS = TimeUnit.SECONDS.toMillis(3)
}

/** Value, trend and age; 2×1 and up. */
class GlucoseWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // The graph carries the targets that decide the range colour.
        val initial = WidgetData.load(withGraph = true)
        val loadedAt = WidgetData.refreshes.value
        provideContent {
            val state = rememberWidgetState(initial, loadedAt)
            GlanceTheme(colors = WidgetColors) { SmallContent(state) }
        }
    }

    private companion object {
        val SMALL = DpSize(110.dp, 48.dp)
        val WIDE = DpSize(180.dp, 48.dp)
    }
}

/** The same plus the 12 h chart; 4×2 and up, resizable. */
class GlucoseChartWidget : GlanceAppWidget() {
    // The chart bitmap is drawn for the widget's real size.
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = WidgetData.load(withGraph = true)
        val loadedAt = WidgetData.refreshes.value
        provideContent {
            val state = rememberWidgetState(initial, loadedAt)
            GlanceTheme(colors = WidgetColors) { LargeContent(state) }
        }
    }
}

/** [initial] until the next refresh request after [loadedAt], then the data stored by then. */
@Composable
private fun rememberWidgetState(initial: WidgetState, loadedAt: Long): WidgetState {
    val refresh by WidgetData.refreshes.collectAsState()
    val state by produceState(initial, refresh) {
        if (refresh != loadedAt) value = WidgetData.load(withGraph = true)
    }
    return state
}

class GlucoseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GlucoseWidget()
}

class GlucoseChartWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GlucoseChartWidget()
}

@Composable
private fun WidgetSurface(content: @Composable () -> Unit) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        content()
    }
}

@Composable
private fun SmallContent(state: WidgetState) {
    WidgetSurface {
        when (state) {
            WidgetState.SignedOut -> Message(LocalContext.current.getString(R.string.widget_sign_in))
            is WidgetState.SignedIn -> if (!state.hasData) {
                Message(LocalContext.current.getString(R.string.widget_no_data))
            } else {
                val description = describe(LocalContext.current, state)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = GlanceModifier.fillMaxWidth().semantics { contentDescription = description },
                ) {
                    RangeBar(state)
                    ValueBlock(state, valueSize = 30)
                }
            }
        }
    }
}

@Composable
private fun LargeContent(state: WidgetState) {
    WidgetSurface {
        when (state) {
            WidgetState.SignedOut -> Message(LocalContext.current.getString(R.string.widget_sign_in))
            is WidgetState.SignedIn -> Column(modifier = GlanceModifier.fillMaxSize().padding(vertical = 4.dp)) {
                state.patientName?.let {
                    Text(it, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp))
                }
                if (!state.hasData) {
                    Message(LocalContext.current.getString(R.string.widget_no_data))
                } else {
                    val description = describe(LocalContext.current, state)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = GlanceModifier.fillMaxWidth().semantics { contentDescription = description },
                    ) {
                        RangeBar(state)
                        ValueBlock(state, valueSize = 34)
                    }
                    state.graph?.let { graph -> Chart(graph, hasName = state.patientName != null) }
                }
            }
        }
    }
}

/** The range as a coloured bar; the same hues as the chart bands. Spoken in the description. */
@Composable
private fun RangeBar(state: WidgetState.SignedIn) {
    val color = when (state.band) {
        BandKind.BELOW_TARGET -> GlucoseRangeColors.belowTarget
        BandKind.IN_TARGET -> GlucoseRangeColors.inTarget
        BandKind.ABOVE_TARGET -> GlucoseRangeColors.aboveTarget
        null -> return
    }
    Box(GlanceModifier.width(5.dp).height(36.dp).cornerRadius(3.dp).background(ColorProvider(color))) {}
    Spacer(GlanceModifier.width(10.dp))
}

@Composable
private fun ValueBlock(state: WidgetState.SignedIn, valueSize: Int) {
    val context = LocalContext.current
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                state.valueText,
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = valueSize.sp, fontWeight = FontWeight.Medium),
            )
            if (state.trendArrow.isNotEmpty()) {
                Text(
                    " " + state.trendArrow,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = (valueSize * 0.75f).sp),
                )
            }
        }
        val age = state.ageMillis?.let { ReadingAge.of(it).text(context) }.orEmpty()
        Text(
            listOf(state.unitText, age).filter { it.isNotEmpty() }.joinToString(" · "),
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
        )
    }
}

/**
 * The chart under the value. The image takes whatever height is left, so it can't be cut off;
 * the bitmap is drawn for the height we expect to be left, so it is barely stretched.
 */
@Composable
private fun ColumnScope.Chart(graph: GlucoseGraph, hasName: Boolean) {
    val context = LocalContext.current
    val size = LocalSize.current
    val density = context.resources.displayMetrics.density
    val widthDp = (size.width.value - 28f).coerceAtLeast(80f)
    val heightDp = (size.height.value - headerHeightDp(context.resources.configuration.fontScale, hasName))
        .coerceIn(40f, 220f)
    val bitmap = renderChartBitmap(
        graph,
        (widthDp * density).roundToInt(),
        (heightDp * density).roundToInt(),
        density,
        ZoneId.systemDefault(),
        ChartBitmapColors.Neutral,
    )
    Spacer(GlanceModifier.height(CHART_GAP_DP.dp))
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = context.getString(R.string.widget_chart_description),
        contentScale = ContentScale.FillBounds,
        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
    )
}

/**
 * Height of everything above the chart in the large widget, in dp. The text is sized in sp, so
 * it grows with the system font size; a line takes about [LINE_HEIGHT] times its font size.
 */
internal fun headerHeightDp(fontScale: Float, hasName: Boolean): Float {
    fun line(sp: Int) = sp * fontScale * LINE_HEIGHT
    val padding = 2 * (8f + 4f) // WidgetSurface and the column, top and bottom
    val name = if (hasName) line(13) else 0f
    val value = maxOf(line(34) + line(13), 36f) // value and unit lines, beside the range bar
    return padding + name + value + CHART_GAP_DP
}

private const val LINE_HEIGHT = 1.32f
private const val CHART_GAP_DP = 6f

@Composable
private fun Message(text: String) {
    Text(text, maxLines = 2, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp))
}

/** One sentence for TalkBack, like the app's main screen. */
private fun describe(context: Context, state: WidgetState.SignedIn): String = with(context) {
    val age = state.ageMillis?.let { ReadingAge.of(it).text(this) }.orEmpty()
    if (state.stale) {
        getString(R.string.main_stale_description, age)
    } else {
        val reading = state.reading!!
        val range = when (state.band) {
            BandKind.BELOW_TARGET -> getString(R.string.range_below)
            BandKind.IN_TARGET -> getString(R.string.range_in)
            BandKind.ABOVE_TARGET -> getString(R.string.range_above)
            null -> null
        }
        listOfNotNull(
            getString(R.string.main_reading_description, reading.formattedValue, reading.unit.label, reading.trend.description, age),
            range,
        ).joinToString(". ")
    }
}
