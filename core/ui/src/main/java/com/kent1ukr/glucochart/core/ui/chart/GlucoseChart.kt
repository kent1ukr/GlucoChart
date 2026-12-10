package com.kent1ukr.glucochart.core.ui.chart

import com.kent1ukr.glucochart.core.presentation.chart.chartPoints
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import com.kent1ukr.glucochart.core.presentation.chart.chartBands
import com.kent1ukr.glucochart.core.presentation.chart.hourMarks
import com.kent1ukr.glucochart.core.presentation.chart.label
import com.kent1ukr.glucochart.core.presentation.chart.labelledMarks
import com.kent1ukr.glucochart.core.presentation.chart.valueMarks
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The range colours; the same in light and dark themes, so low, in range and high never change. */
object GlucoseRangeColors {
    val belowTarget = Color(0xFFE53935)
    val inTarget = Color(0xFF43A047)
    val aboveTarget = Color(0xFFFDD835)
}

/** Colours that depend on the app's theme. */
data class ChartColors(
    val line: Color,
    val label: Color,
    val majorHourLine: Color,
    val minorHourLine: Color,
    /** Low alpha: the bands only tint the chart, the line stays the main element. */
    val bandAlpha: Float = 0.18f,
) {
    companion object {
        // Hour lines are only orientation; they must not compete with the glucose line.
        private const val HOUR_LINE_ALPHA = 0.2f

        fun onDark(line: Color, label: Color) = ChartColors(
            line = line,
            label = label,
            majorHourLine = Color.White.copy(alpha = HOUR_LINE_ALPHA),
            minorHourLine = Color.Gray.copy(alpha = HOUR_LINE_ALPHA),
        )

        fun onLight(line: Color, label: Color) = ChartColors(
            line = line,
            label = label,
            majorHourLine = Color.Black.copy(alpha = HOUR_LINE_ALPHA),
            minorHourLine = Color.Gray.copy(alpha = HOUR_LINE_ALPHA + 0.1f),
            bandAlpha = 0.22f,
        )
    }
}

/**
 * The glucose line over the target bands, with hour lines, value lines with their values, and time labels underneath.
 * [labelStyle] sets the labels' font; its colour comes from [colors].
 */
@Composable
fun GlucoseChart(
    graph: GlucoseGraph,
    colors: ChartColors,
    labelStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val lineColor = colors.line
    val labelStyle = labelStyle.copy(color = colors.label)
    val zone = remember { ZoneId.systemDefault() }
    val context = LocalContext.current
    val timeFormat = remember(context) {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h a")
    }
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        val dotRadius = 3.dp.toPx()
        val labelHeight = textMeasurer.measure("00:00", labelStyle).size.height + 2.dp.toPx()
        // The plot is a rounded card; the data is inset so the corners only round off the tinted
        // background, never the line, the end dot or an hour line. Labels go in a strip under it.
        val plotSize = Size(size.width, size.height - labelHeight)
        val insetX = 8.dp.toPx()
        val insetY = 6.dp.toPx()
        val width = plotSize.width - 2 * insetX
        val height = plotSize.height - 2 * insetY
        val origin = Offset(insetX, insetY)
        val card = Path().apply {
            addRoundRect(RoundRect(Rect(Offset.Zero, plotSize), CornerRadius(12.dp.toPx())))
        }

        val marks = hourMarks(graph.points, zone, width)
        clipPath(card) {
            chartBands(graph.points, graph.targetLowMgDl, graph.targetHighMgDl, height).forEach { band ->
                val color = when (band.kind) {
                    BandKind.BELOW_TARGET -> GlucoseRangeColors.belowTarget
                    BandKind.IN_TARGET -> GlucoseRangeColors.inTarget
                    BandKind.ABOVE_TARGET -> GlucoseRangeColors.aboveTarget
                }.copy(alpha = colors.bandAlpha)
                // Bands touching the data area's edge extend into the inset, so the card is fully tinted.
                val top = if (band.top <= 0f) 0f else origin.y + band.top
                val bottom = if (band.bottom >= height) plotSize.height else origin.y + band.bottom
                drawRect(color, topLeft = Offset(0f, top), size = Size(plotSize.width, bottom - top))
            }

            val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
            // A line at every 2 mmol/L (40 mg/dL), styled like the dashed hour lines.
            val values = valueMarks(graph.points, height, minGap = 8.dp.toPx())
            values.forEach { mark ->
                drawLine(
                    color = colors.minorHourLine,
                    start = Offset(0f, origin.y + mark.y),
                    end = Offset(plotSize.width, origin.y + mark.y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                )
            }
            marks.forEach { mark ->
                drawLine(
                    color = if (mark.major) colors.majorHourLine else colors.minorHourLine,
                    start = Offset(origin.x + mark.x, 0f),
                    end = Offset(origin.x + mark.x, plotSize.height),
                    strokeWidth = if (mark.major) 0.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (mark.major) null else dash,
                )
            }

            // The value sits just above its line at the left, where the oldest data is.
            val valueStyle = labelStyle.copy(color = colors.label.copy(alpha = 0.7f))
            val valueLabelHeight = textMeasurer.measure("0", valueStyle).size.height.toFloat()
            labelledMarks(values, valueLabelHeight + 2.dp.toPx(), height).forEach { mark ->
                val label = textMeasurer.measure(mark.label(), valueStyle)
                val lineY = origin.y + mark.y
                val above = lineY - label.size.height - 1.dp.toPx()
                val top = if (above >= 0f) above else lineY + 1.dp.toPx()
                drawText(label, topLeft = Offset(origin.x + 2.dp.toPx(), top))
            }

            val offsets = chartPoints(graph.points, width, height).map { origin + Offset(it.x, it.y) }
            val path = Path().apply {
                offsets.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) }
            }
            drawPath(
                path,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(lineColor, radius = dotRadius, center = offsets.last())
        }

        val labelGap = 4.dp.toPx()
        var previousLabelEnd = Float.NEGATIVE_INFINITY
        marks.filter { it.major }.forEach { mark ->
            val label = textMeasurer.measure(
                timeFormat.format(Instant.ofEpochMilli(mark.millis).atZone(zone)),
                labelStyle,
            )
            // A label that can't sit centred under its line (too close to an edge or to the
            // previous label) is left out rather than shifted, so labels never point at the
            // wrong line.
            val left = origin.x + mark.x - label.size.width / 2f
            val right = left + label.size.width
            if (left >= 0f && right <= size.width && left >= previousLabelEnd + labelGap) {
                drawText(label, topLeft = Offset(left, plotSize.height + 2.dp.toPx()))
                previousLabelEnd = right
            }
        }
    }
}
