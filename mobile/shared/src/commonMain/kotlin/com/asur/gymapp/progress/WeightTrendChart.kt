package com.asur.gymapp.progress

import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Raw weigh-in dots: dimmer than the trend line so the line reads first. */
private val WeighInDot = Color(0xFF6F64A8)

/**
 * Body weight chart: the smoothed trend as a line over the raw weigh-ins as
 * dots, with kg gridlines on the right and dates along the bottom.
 *
 * X-position follows elapsed days, not list index, so logging gaps show as gaps.
 * Press and drag across the chart to read one day's weigh-in and trend; lifting
 * the finger, or scrolling the page, puts it away.
 *
 * Needs at least two points; the screen shows its own message otherwise.
 */
@Composable
fun WeightTrendChart(points: List<WeightTrendPoint>) {
    if (points.size < 2) return

    val firstDate = points.first().date
    val lastDate = points.last().date
    val totalDays = firstDate.daysUntil(lastDate).coerceAtLeast(1)
    val ticks = remember(points) {
        weightAxisTicks(
            low = points.minOf { minOf(it.weight, it.trend) },
            high = points.maxOf { maxOf(it.weight, it.trend) },
        )
    }
    val dates = remember(firstDate, lastDate) { weightAxisDates(firstDate, lastDate) }

    val lineColor = MaterialTheme.colorScheme.primary
    val surface = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    val axisStyle = TextStyle(fontSize = 10.sp, color = AppColors.TextTertiary)
    val dateStyle = TextStyle(fontSize = 11.sp, color = AppColors.TextTertiary)
    val tipDateStyle = TextStyle(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val tipValueStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    val tipTrendStyle = TextStyle(fontSize = 11.sp, color = AppColors.OnAccentContainer)

    // Finger position along the chart while pressing, null otherwise.
    var scrubX by remember { mutableStateOf<Float?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(points) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        scrubX = down.position.x
                        while (true) {
                            // Final pass: by now the page's scroll has had its say.
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || change.isConsumed) break
                            scrubX = change.position.x
                        }
                        scrubX = null
                    }
                }
        ) {
            val axisWidth = 34.dp.toPx()
            val dateRow = 22.dp.toPx()
            val pad = 8.dp.toPx()
            val plotW = size.width - axisWidth
            val plotBottom = size.height - dateRow
            val plotH = plotBottom - pad * 2
            val low = ticks.first()
            val high = ticks.last()

            fun xFor(date: LocalDate): Float = plotW * (firstDate.daysUntil(date).toFloat() / totalDays)
            fun yFor(kg: Double): Float = pad + plotH * (1f - ((kg - low) / (high - low)).toFloat())

            // Gridlines with their kg labels on the right.
            ticks.forEach { kg ->
                val y = yFor(kg)
                drawLine(
                    color = AppColors.Divider,
                    start = Offset(0f, y),
                    end = Offset(plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
                )
                val label = measurer.measure(axisLabel(kg), axisStyle)
                drawText(label, topLeft = Offset(size.width - label.size.width, y - label.size.height / 2f))
            }

            // Dates along the bottom; the first and last hug the edges.
            dates.forEach { (date, text) ->
                val label = measurer.measure(text, dateStyle)
                val x = (xFor(date) - label.size.width / 2f).coerceIn(0f, plotW - label.size.width)
                drawText(label, topLeft = Offset(x, size.height - label.size.height))
            }

            val line = Path().apply {
                points.forEachIndexed { i, p ->
                    if (i == 0) moveTo(xFor(p.date), yFor(p.trend)) else lineTo(xFor(p.date), yFor(p.trend))
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(xFor(lastDate), plotBottom)
                lineTo(xFor(firstDate), plotBottom)
                close()
            }
            drawPath(
                path = area,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0f)),
                    startY = 0f,
                    endY = plotBottom
                )
            )
            points.forEach { p ->
                drawCircle(color = WeighInDot, radius = 2.5.dp.toPx(), center = Offset(xFor(p.date), yFor(p.weight)))
            }
            drawPath(
                path = line,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val end = Offset(xFor(lastDate), yFor(points.last().trend))
            drawCircle(color = lineColor.copy(alpha = 0.22f), radius = 7.dp.toPx(), center = end)
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = end)

            // Press-and-drag readout for the weigh-in nearest the finger.
            val finger = scrubX ?: return@Canvas
            val picked = points.minBy { kotlin.math.abs(xFor(it.date) - finger) }
            val x = xFor(picked.date)
            drawLine(
                color = AppColors.OnAccentContainer.copy(alpha = 0.5f),
                start = Offset(x, 0f),
                end = Offset(x, plotBottom),
                strokeWidth = 1.dp.toPx()
            )
            drawCircle(color = surface, radius = 4.dp.toPx(), center = Offset(x, yFor(picked.weight)))
            drawCircle(
                color = AppColors.OnAccentContainer,
                radius = 4.dp.toPx(),
                center = Offset(x, yFor(picked.weight)),
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(color = surface, radius = 6.5.dp.toPx(), center = Offset(x, yFor(picked.trend)))
            drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(x, yFor(picked.trend)))

            val tipDate = measurer.measure(formatDayMonth(picked.date.toString()), tipDateStyle)
            val tipValue = measurer.measure("${picked.weight.oneDecimal()} kg", tipValueStyle)
            val tipTrend = measurer.measure("trend ${picked.trend.oneDecimal()} kg", tipTrendStyle)
            val inner = 10.dp.toPx()
            val gap = 2.dp.toPx()
            val tipW = maxOf(tipDate.size.width, tipValue.size.width, tipTrend.size.width) + inner * 2
            val tipH = tipDate.size.height + tipValue.size.height + tipTrend.size.height + gap * 2 + 8.dp.toPx() * 2
            // Beside the line, on whichever side has room.
            val side = 10.dp.toPx()
            val tipX = if (x + side + tipW <= plotW) x + side else (x - side - tipW).coerceAtLeast(0f)
            val tipY = 0f
            val corner = CornerRadius(12.dp.toPx())
            drawRoundRect(AppColors.AccentContainer, Offset(tipX, tipY), Size(tipW, tipH), corner)
            drawRoundRect(AppColors.HeatLow, Offset(tipX, tipY), Size(tipW, tipH), corner, style = Stroke(1.dp.toPx()))
            var textY = tipY + 8.dp.toPx()
            drawText(tipDate, topLeft = Offset(tipX + inner, textY)); textY += tipDate.size.height + gap
            drawText(tipValue, topLeft = Offset(tipX + inner, textY)); textY += tipValue.size.height + gap
            drawText(tipTrend, topLeft = Offset(tipX + inner, textY))
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendItem(label = "Trend") {
                Box(Modifier.width(14.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(lineColor))
            }
            LegendItem(label = "Weigh-ins") {
                Box(Modifier.size(6.dp).clip(CircleShape).background(WeighInDot))
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        swatch()
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
