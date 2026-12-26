package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProfileAnalyticsPoint
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientPink
import java.util.Locale
import kotlin.math.roundToInt

private val AnalyticsEmerald = Color(0xFF10B981)

@Composable
fun ProfileReachAreaChart(
    series: List<ProfileAnalyticsPoint>,
    showReach: Boolean,
    showImpressions: Boolean,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (series.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val labelStyle = remember(axisTextColor) {
        TextStyle(color = axisTextColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }

    val maxVal = remember(series, showReach, showImpressions) {
        val raw = series.maxOfOrNull { pt ->
            maxOf(
                if (showReach) pt.reach else 0,
                if (showImpressions) pt.impressions else 0
            )
        } ?: 10
        raw.coerceAtLeast(10)
    }

    val safeIndex = selectedIndex.coerceIn(0, series.lastIndex)
    val desc = remember(series, safeIndex) {
        val pt = series[safeIndex]
        "Profile reach trend graph across ${series.size} days. Selected ${pt.dayLabel}: reach ${pt.reach}, impressions ${pt.impressions}."
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = desc }
            .chartPointerSelection(series.size, 42f, 12f, onSelectIndex)
    ) {
        val leftPad = 42.dp.toPx()
        val rightPad = 12.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 26.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val stepX = if (series.size <= 1) 0f else chartW / (series.size - 1).toFloat()
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        // Grid + Y-axis labels
        for (i in 0..3) {
            val ratio = i / 3f
            val y = topPad + chartH * (1f - ratio)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(leftPad + chartW, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (i == 0) null else dash
            )
            val tick = (maxVal * ratio).roundToInt()
            val measured = textMeasurer.measure(formatCompactCount(tick), style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                )
            )
        }

        // Sampled X-axis labels
        sampleDateIndices(series.size).forEach { idx ->
            val x = if (series.size <= 1) leftPad + chartW / 2f else leftPad + idx * stepX
            val measured = textMeasurer.measure(series[idx].dayLabel, style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (x - measured.size.width / 2f).coerceIn(leftPad - 4.dp.toPx(), size.width - measured.size.width),
                    y = topPad + chartH + 8.dp.toPx()
                )
            )
        }

        // Crosshair
        val selX = if (series.size <= 1) leftPad + chartW / 2f else leftPad + safeIndex * stepX
        drawLine(
            color = axisTextColor.copy(alpha = 0.35f),
            start = Offset(selX, topPad),
            end = Offset(selX, topPad + chartH),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash
        )

        fun drawCurveSeries(
            color: Color,
            fillArea: Boolean,
            strokeDp: Float,
            selector: (ProfileAnalyticsPoint) -> Int
        ) {
            val pts = series.mapIndexed { idx, pt ->
                val x = if (series.size <= 1) leftPad + chartW / 2f else leftPad + idx * stepX
                val y = topPad + chartH * (1f - (selector(pt).toFloat() / maxVal.toFloat()).coerceIn(0f, 1f))
                Offset(x, y)
            }
            val linePath = buildCubicPath(pts)
            if (fillArea && pts.size >= 2) {
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, topPad + chartH)
                    lineTo(pts.first().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.02f)),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )
            }
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = strokeDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val selPt = pts[safeIndex]
            drawCircle(color = color.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = selPt)
            drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = selPt)
            drawCircle(color = color, radius = 3.2.dp.toPx(), center = selPt)
        }

        if (showImpressions) {
            drawCurveSeries(
                color = IgGradientDeepPurple,
                fillArea = !showReach,
                strokeDp = 2.2f
            ) { it.impressions }
        }
        if (showReach) {
            drawCurveSeries(
                color = IgBlue,
                fillArea = true,
                strokeDp = 2.8f
            ) { it.reach }
        }
    }
}

@Composable
fun PostEngagementRateBarChart(
    series: List<ProfileAnalyticsPoint>,
    averageRatePercent: Float,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (series.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val labelStyle = remember(axisTextColor) {
        TextStyle(color = axisTextColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }

    val maxRate = remember(series, averageRatePercent) {
        val peak = maxOf(series.maxOfOrNull { it.engagementRatePercent } ?: 0f, averageRatePercent)
        (peak * 1.25f).coerceAtLeast(2f)
    }

    val safeIndex = selectedIndex.coerceIn(0, series.lastIndex)
    val desc = remember(series, safeIndex) {
        val pt = series[safeIndex]
        String.format(
            Locale.US,
            "Post engagement rate bar chart across %d days. Selected %s: %.1f percent.",
            series.size,
            pt.dayLabel,
            pt.engagementRatePercent
        )
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = desc }
            .chartPointerSelection(series.size, 40f, 10f, onSelectIndex)
    ) {
        val leftPad = 40.dp.toPx()
        val rightPad = 10.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 26.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        // Y-axis gridlines
        for (i in 0..3) {
            val ratio = i / 3f
            val y = topPad + chartH * (1f - ratio)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(leftPad + chartW, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (i == 0) null else dash
            )
            val tickText = String.format(Locale.US, "%.1f%%", maxRate * ratio)
            val measured = textMeasurer.measure(tickText, style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 5.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                )
            )
        }

        // Bars
        val slotW = chartW / series.size.toFloat()
        val barW = (slotW * 0.62f).coerceIn(3.dp.toPx(), 20.dp.toPx())
        series.forEachIndexed { idx, pt ->
            val centerX = leftPad + slotW * idx + slotW / 2f
            val normalized = (pt.engagementRatePercent / maxRate).coerceIn(0f, 1f)
            val barH = (chartH * normalized).coerceAtLeast(if (pt.engagementRatePercent > 0f) 2.dp.toPx() else 0f)
            val isSelected = idx == safeIndex
            drawRoundRect(
                color = if (isSelected) IgGradientPink else IgGradientPink.copy(alpha = 0.42f),
                topLeft = Offset(centerX - barW / 2f, topPad + chartH - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }

        // Average benchmark line
        if (averageRatePercent > 0f) {
            val avgY = topPad + chartH * (1f - (averageRatePercent / maxRate).coerceIn(0f, 1f))
            drawLine(
                color = IgBlue.copy(alpha = 0.8f),
                start = Offset(leftPad, avgY),
                end = Offset(leftPad + chartW, avgY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dash
            )
        }

        // X-axis date ticks
        sampleDateIndices(series.size).forEach { idx ->
            val centerX = leftPad + slotW * idx + slotW / 2f
            val measured = textMeasurer.measure(series[idx].dayLabel, style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (centerX - measured.size.width / 2f).coerceIn(leftPad - 4.dp.toPx(), size.width - measured.size.width),
                    y = topPad + chartH + 8.dp.toPx()
                )
            )
        }
    }
}

@Composable
fun FollowerGrowthTrendChart(
    series: List<ProfileAnalyticsPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (series.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val labelStyle = remember(axisTextColor) {
        TextStyle(color = axisTextColor, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }

    val (minFollowers, maxFollowers) = remember(series) {
        val rawMin = series.minOf { it.followersTotal }
        val rawMax = series.maxOf { it.followersTotal }
        if (rawMax == rawMin) {
            val pad = (rawMax * 0.05f).roundToInt().coerceAtLeast(10)
            (rawMin - pad).coerceAtLeast(0) to (rawMax + pad)
        } else {
            val span = (rawMax - rawMin).toFloat()
            val pad = (span * 0.15f).roundToInt().coerceAtLeast(2)
            (rawMin - pad).coerceAtLeast(0) to (rawMax + pad)
        }
    }
    val span = (maxFollowers - minFollowers).coerceAtLeast(1)

    val safeIndex = selectedIndex.coerceIn(0, series.lastIndex)
    val desc = remember(series, safeIndex) {
        val pt = series[safeIndex]
        "Follower growth trend chart across ${series.size} days. Selected ${pt.dayLabel}: ${pt.followersTotal} followers, plus ${pt.netFollowersDelta} net."
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = desc }
            .chartPointerSelection(series.size, 44f, 12f, onSelectIndex)
    ) {
        val leftPad = 44.dp.toPx()
        val rightPad = 12.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 26.dp.toPx()
        val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val stepX = if (series.size <= 1) 0f else chartW / (series.size - 1).toFloat()
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

        for (i in 0..3) {
            val ratio = i / 3f
            val y = topPad + chartH * (1f - ratio)
            drawLine(
                color = gridColor,
                start = Offset(leftPad, y),
                end = Offset(leftPad + chartW, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (i == 0) null else dash
            )
            val tickVal = minFollowers + (span * ratio).roundToInt()
            val measured = textMeasurer.measure(formatCompactCount(tickVal), style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - measured.size.height)
                )
            )
        }

        sampleDateIndices(series.size).forEach { idx ->
            val x = if (series.size <= 1) leftPad + chartW / 2f else leftPad + idx * stepX
            val measured = textMeasurer.measure(series[idx].dayLabel, style = labelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (x - measured.size.width / 2f).coerceIn(leftPad - 4.dp.toPx(), size.width - measured.size.width),
                    y = topPad + chartH + 8.dp.toPx()
                )
            )
        }

        val pts = series.mapIndexed { idx, pt ->
            val x = if (series.size <= 1) leftPad + chartW / 2f else leftPad + idx * stepX
            val normalized = ((pt.followersTotal - minFollowers).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            Offset(x, topPad + chartH * (1f - normalized))
        }

        val selPt = pts[safeIndex]
        drawLine(
            color = axisTextColor.copy(alpha = 0.35f),
            start = Offset(selPt.x, topPad),
            end = Offset(selPt.x, topPad + chartH),
            strokeWidth = 1.dp.toPx(),
            pathEffect = dash
        )

        val linePath = buildCubicPath(pts)
        if (pts.size >= 2) {
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(pts.last().x, topPad + chartH)
                lineTo(pts.first().x, topPad + chartH)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(AnalyticsEmerald.copy(alpha = 0.28f), AnalyticsEmerald.copy(alpha = 0.02f)),
                    startY = topPad,
                    endY = topPad + chartH
                )
            )
        }

        drawPath(
            path = linePath,
            color = AnalyticsEmerald,
            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        drawCircle(color = AnalyticsEmerald.copy(alpha = 0.22f), radius = 8.dp.toPx(), center = selPt)
        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = selPt)
        drawCircle(color = AnalyticsEmerald, radius = 3.2.dp.toPx(), center = selPt)
    }
}

private fun Modifier.chartPointerSelection(
    count: Int,
    leftPadDp: Float,
    rightPadDp: Float,
    onSelectIndex: (Int) -> Unit
): Modifier {
    if (count <= 1) return this
    return this
        .pointerInput(count) {
            detectTapGestures { offset ->
                val leftPx = leftPadDp.dp.toPx()
                val rightPx = rightPadDp.dp.toPx()
                val w = (size.width - leftPx - rightPx).coerceAtLeast(1f)
                val rel = (offset.x - leftPx).coerceIn(0f, w)
                val idx = ((rel / w) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                onSelectIndex(idx)
            }
        }
        .pointerInput(count) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                val leftPx = leftPadDp.dp.toPx()
                val rightPx = rightPadDp.dp.toPx()
                val w = (size.width - leftPx - rightPx).coerceAtLeast(1f)
                val rel = (change.position.x - leftPx).coerceIn(0f, w)
                val idx = ((rel / w) * (count - 1)).roundToInt().coerceIn(0, count - 1)
                onSelectIndex(idx)
            }
        }
}

private fun buildCubicPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 0 until points.lastIndex) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val ctrlX = (p0.x + p1.x) / 2f
        path.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
    }
    return path
}

private fun sampleDateIndices(count: Int): List<Int> = when {
    count <= 1 -> listOf(0)
    count <= 7 -> listOf(0, count / 2, count - 1).distinct()
    count <= 14 -> listOf(0, 4, 9, count - 1).distinct()
    else -> listOf(0, 7, 14, 21, count - 1).distinct()
}

internal fun formatCompactCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(Locale.US, "%.1fk", value / 1_000f)
    else -> value.coerceAtLeast(0).toString()
}
