package com.infer.adguardhome.ui.oneui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

data class ChartSeries(
    val label: String,
    val values: List<Long>,
    val color: Color,
)

// The API provides ordered aggregate buckets, not exact timestamps. Show a relative
// interval rather than inventing a clock time, and pin the latest bucket at the right edge.
internal fun chartBucketLabel(index: Int, pointCount: Int, unitLabel: String): String {
    if (index !in 0 until pointCount) return "Весь период"
    val age = pointCount - 1 - index
    return if (age == 0) {
        if (unitLabel == "д") "Последний день" else "Последний час"
    } else "$age $unitLabel назад"
}

internal fun chartPointIndex(x: Float, width: Float, padding: Float, count: Int): Int {
    if (count < 2) return if (count == 1) 0 else -1
    val plotWidth = (width - 2 * padding).coerceAtLeast(1f)
    return (((x - padding) / plotWidth).coerceIn(0f, 1f) * (count - 1)).roundToInt()
}

@Composable
fun OneUiAreaLineChart(
    series: List<ChartSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 136.dp,
    unitLabel: String = "ч",
    seriesKey: Any? = null,
) {
    val colors = OneUiTheme.colors
    val pointCount = series.maxOfOrNull { it.values.size } ?: 0
    var selectedIndex by remember(seriesKey, pointCount, unitLabel) { mutableIntStateOf(-1) }
    val peak = series.flatMap { it.values }.maxOrNull()?.coerceAtLeast(0L) ?: 0L
    val maxVal = max(1L, peak)
    val chartDescription = chartBucketLabel(selectedIndex, pointCount, unitLabel)

    Column(modifier = modifier.fillMaxWidth()) {
        // Always reserve the same legend space. The overview already shows aggregate totals.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            series.forEach { s ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(s.color))
                    Column(Modifier.weight(1f)) {
                        Text(s.label, style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (selectedIndex in s.values.indices) formatCompactCount(s.values[selectedIndex])
                            else if (selectedIndex >= 0) "—" else "Всего ${formatCompactCount(s.values.sum())}",
                            style = MaterialTheme.typography.titleSmall, color = s.color,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (pointCount < 2) {
            Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
                Text("Недостаточно данных для графика", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
            return
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Y-axis labels are part of the layout, not superimposed on the chart.
            Column(Modifier.width(40.dp).height(height), verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End) {
                listOf(peak, peak / 2, 0L).forEach { label ->
                    Text(formatCompactCount(label), style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Clip)
                }
            }
            Spacer(Modifier.width(4.dp))
            Canvas(
                modifier = Modifier.weight(1f).height(height)
                    .semantics { contentDescription = "График DNS. $chartDescription" }
                    .pointerInput(pointCount, seriesKey, unitLabel) {
                        detectTapGestures { offset ->
                            val idx = chartPointIndex(offset.x, size.width.toFloat(), 6.dp.toPx(), pointCount)
                            selectedIndex = if (selectedIndex == idx) -1 else idx
                        }
                    },
            ) {
                val inset = 6.dp.toPx()
                val topPad = 8.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val plotWidth = (size.width - 2 * inset).coerceAtLeast(1f)
                val stepX = plotWidth / (pointCount - 1)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f)
                repeat(3) { i ->
                    val y = topPad + chartHeight * i / 2f
                    drawLine(colors.divider, Offset(inset, y), Offset(inset + plotWidth, y),
                        strokeWidth = 1.dp.toPx(), pathEffect = dashEffect)
                }
                if (selectedIndex in 0 until pointCount) {
                    val x = inset + selectedIndex * stepX
                    drawLine(colors.textSecondary.copy(alpha = 0.55f), Offset(x, topPad),
                        Offset(x, topPad + chartHeight), strokeWidth = 1.dp.toPx())
                }
                series.forEach { s ->
                    if (s.values.isEmpty()) return@forEach
                    val points = s.values.mapIndexed { idx, value ->
                        Offset(inset + idx * stepX,
                            topPad + chartHeight * (1f - (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)))
                    }
                    if (points.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 0 until points.lastIndex) {
                                val p0 = points[i]; val p1 = points[i + 1]; val midX = (p0.x + p1.x) / 2f
                                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, topPad + chartHeight)
                            lineTo(points.first().x, topPad + chartHeight)
                            close()
                        }
                        drawPath(fillPath, Brush.verticalGradient(listOf(s.color.copy(alpha = 0.18f), Color.Transparent),
                            startY = topPad, endY = topPad + chartHeight))
                        drawPath(linePath, s.color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    } else {
                        drawCircle(s.color, radius = 3.dp.toPx(), center = points.first())
                    }
                    if (selectedIndex in points.indices) {
                        val selected = points[selectedIndex]
                        drawCircle(colors.card, radius = 5.dp.toPx(), center = selected)
                        drawCircle(s.color, radius = 3.5.dp.toPx(), center = selected)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 44.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("−${pointCount - 1} $unitLabel", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text("Сейчас", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        // A single, stable control row replaces the two lines and avoids height jumps on tap.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(enabled = selectedIndex != 0,
                onClick = { selectedIndex = if (selectedIndex < 0) pointCount - 1 else selectedIndex - 1 }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Предыдущий интервал",
                    tint = if (selectedIndex != 0) colors.textPrimary else colors.textTertiary)
            }
            Text(chartDescription, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            // Reserve the reset button width even with no selection, so controls don't shift.
            if (selectedIndex >= 0) {
                IconButton(onClick = { selectedIndex = -1 }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Сбросить выбор", tint = colors.accent)
                }
            } else Spacer(Modifier.size(48.dp))
            IconButton(enabled = selectedIndex != pointCount - 1,
                onClick = { selectedIndex = if (selectedIndex < 0) 0 else selectedIndex + 1 }) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Следующий интервал",
                    tint = if (selectedIndex != pointCount - 1) colors.textPrimary else colors.textTertiary)
            }
        }
    }
}

@Composable
fun OneUiDonutRatio(
    ratio: Float,
    accentColor: Color,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
) {
    val colors = OneUiTheme.colors
    val animatedRatio by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "donutRatio",
    )
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 9.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            drawArc(
                color = colors.cardElevated,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            drawArc(
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * animatedRatio,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold,
            )
            if (centerSubtitle.isNotBlank()) {
                Text(text = centerSubtitle, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
        }
    }
}

@Composable
fun OneUiHorizontalBarItem(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = OneUiTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.cardElevated),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(barColor),
            )
        }
    }
}

fun formatCompactCount(value: Long): String = when {
    value >= 1_000_000 -> String.format("%.1fM", value / 1_000_000.0)
    value >= 10_000 -> String.format("%.1fK", value / 1_000.0)
    value >= 1_000 -> String.format("%.2fK", value / 1_000.0)
    else -> value.toString()
}
