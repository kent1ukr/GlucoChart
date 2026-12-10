package com.kent1ukr.glucochart.core.android.chart

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import com.kent1ukr.glucochart.core.domain.model.GlucoseGraph
import com.kent1ukr.glucochart.core.presentation.chart.BandKind
import com.kent1ukr.glucochart.core.presentation.chart.chartBands
import com.kent1ukr.glucochart.core.presentation.chart.chartPoints
import com.kent1ukr.glucochart.core.presentation.chart.hourMarks
import com.kent1ukr.glucochart.core.presentation.chart.label
import com.kent1ukr.glucochart.core.presentation.chart.labelledMarks
import com.kent1ukr.glucochart.core.presentation.chart.valueMarks
import java.io.ByteArrayOutputStream
import java.time.ZoneId

// Tiles and home-screen widgets can't draw paths, so the chart is a bitmap. Colours follow the
// app's chart (GlucoseChart).
private const val BAND_ALPHA = 46 // ≈ 0.18
private const val BELOW_TARGET_COLOR = 0xE53935
private const val IN_TARGET_COLOR = 0x43A047
private const val ABOVE_TARGET_COLOR = 0xFDD835
private const val HOUR_LINE_ALPHA = 51 // ≈ 0.2

private fun withAlpha(rgb: Int, alpha: Int) = (alpha shl 24) or rgb

/** The colours that depend on the background; the range bands are the same everywhere. */
data class ChartBitmapColors(
    val line: Int,
    val majorHourLine: Int,
    val minorHourLine: Int,
    /** The values on the value lines. */
    val valueLabel: Int,
) {
    companion object {
        /** On a black background: the watch tile. */
        val OnDark = ChartBitmapColors(
            line = 0xFFA8C7FA.toInt(),
            majorHourLine = withAlpha(0xFFFFFF, HOUR_LINE_ALPHA),
            minorHourLine = withAlpha(0x888888, HOUR_LINE_ALPHA),
            valueLabel = withAlpha(0xFFFFFF, 0xAA),
        )

        /**
         * Readable on light and dark backgrounds alike: home-screen widgets keep a drawn bitmap
         * when the system switches between day and night, so it can't follow the theme.
         */
        val Neutral = ChartBitmapColors(
            line = 0xFF26A69A.toInt(),
            majorHourLine = withAlpha(0x888888, 0x66),
            minorHourLine = withAlpha(0x888888, 0x44),
            valueLabel = withAlpha(0x888888, 0xFF),
        )
    }
}

/** PNG bytes of [graph] drawn at [widthPx] × [heightPx]. */
fun renderChartPng(
    graph: GlucoseGraph,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    zone: ZoneId,
    colors: ChartBitmapColors = ChartBitmapColors.OnDark,
): ByteArray {
    val bitmap = renderChartBitmap(graph, widthPx, heightPx, density, zone, colors)
    return ByteArrayOutputStream().use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        out.toByteArray()
    }
}

/** [graph] drawn at [widthPx] × [heightPx]; the caller owns the bitmap. */
fun renderChartBitmap(
    graph: GlucoseGraph,
    widthPx: Int,
    heightPx: Int,
    density: Float,
    zone: ZoneId,
    colors: ChartBitmapColors = ChartBitmapColors.OnDark,
): Bitmap {
    val bitmap = createBitmap(widthPx, heightPx)
    val canvas = Canvas(bitmap)
    fun dp(value: Float) = value * density

    // Like the app: a rounded card, with the data inset so the corners never cut the line.
    val insetX = dp(6f)
    val insetY = dp(5f)
    val width = widthPx - 2 * insetX
    val height = heightPx - 2 * insetY
    canvas.clipPath(Path().apply {
        addRoundRect(RectF(0f, 0f, widthPx.toFloat(), heightPx.toFloat()), dp(10f), dp(10f), Path.Direction.CW)
    })

    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    chartBands(graph.points, graph.targetLowMgDl, graph.targetHighMgDl, height).forEach { band ->
        fill.color = withAlpha(
            when (band.kind) {
                BandKind.BELOW_TARGET -> BELOW_TARGET_COLOR
                BandKind.IN_TARGET -> IN_TARGET_COLOR
                BandKind.ABOVE_TARGET -> ABOVE_TARGET_COLOR
            },
            BAND_ALPHA,
        )
        // Bands touching the data area's edge extend into the inset, so the card is fully tinted.
        val top = if (band.top <= 0f) 0f else insetY + band.top
        val bottom = if (band.bottom >= height) heightPx.toFloat() else insetY + band.bottom
        canvas.drawRect(0f, top, widthPx.toFloat(), bottom, fill)
    }

    val hourLine = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val dash = DashPathEffect(floatArrayOf(dp(3f), dp(3f)), 0f)
    // A line at every 2 mmol/L (40 mg/dL), styled like the dashed hour lines.
    val valueLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = colors.minorHourLine
        strokeWidth = dp(1f)
        pathEffect = dash
    }
    val values = valueMarks(graph.points, height, minGap = dp(8f))
    values.forEach { mark ->
        canvas.drawLine(0f, insetY + mark.y, widthPx.toFloat(), insetY + mark.y, valueLine)
    }
    // The value sits just above its line at the left, where the oldest data is.
    val valueText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.valueLabel
        textSize = dp(10f)
    }
    val textHeight = valueText.descent() - valueText.ascent()
    labelledMarks(values, textHeight + dp(2f), height).forEach { mark ->
        val lineY = insetY + mark.y
        val aboveBaseline = lineY - dp(1f) - valueText.descent()
        val baseline = if (aboveBaseline - textHeight >= 0f) aboveBaseline else lineY + dp(1f) - valueText.ascent()
        canvas.drawText(mark.label(), insetX + dp(2f), baseline, valueText)
    }
    hourMarks(graph.points, zone, width).forEach { mark ->
        hourLine.color = if (mark.major) colors.majorHourLine else colors.minorHourLine
        hourLine.strokeWidth = if (mark.major) dp(0.5f) else dp(1f)
        hourLine.pathEffect = if (mark.major) null else dash
        canvas.drawLine(insetX + mark.x, 0f, insetX + mark.x, heightPx.toFloat(), hourLine)
    }

    val points = chartPoints(graph.points, width, height)
    val line = Path()
    points.forEachIndexed { i, p ->
        if (i == 0) line.moveTo(insetX + p.x, insetY + p.y) else line.lineTo(insetX + p.x, insetY + p.y)
    }
    canvas.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.line
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    })
    val last = points.last()
    canvas.drawCircle(insetX + last.x, insetY + last.y, dp(3f), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colors.line })
    return bitmap
}
