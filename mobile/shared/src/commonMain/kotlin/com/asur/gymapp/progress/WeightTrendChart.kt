package com.asur.gymapp.progress

import com.asur.gymapp.core.formatDayMonth
import com.asur.gymapp.core.oneDecimal
import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * Custom-drawn line chart for weight trend over time. Points are (date, kg) pairs,
 * expected pre-sorted ascending by date. X-position is proportional to actual
 * elapsed days, not array index — so irregular logging gaps show correctly
 * rather than implying evenly-spaced readings.
 *
 * Needs at least two points; the screen shows its own message otherwise.
 */
@Composable
fun WeightTrendChart(points: List<Pair<LocalDate, Double>>) {
    if (points.size < 2) return

    val minWeight = points.minOf { it.second }
    val maxWeight = points.maxOf { it.second }
    val range = (maxWeight - minWeight).coerceAtLeast(0.5)
    val paddedMin = minWeight - range * 0.15
    val paddedMax = maxWeight + range * 0.15

    val firstDate = points.first().first
    val lastDate = points.last().first
    val totalDays = firstDate.daysUntil(lastDate).coerceAtLeast(1)

    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = AppColors.Divider

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width
            // Room at the top and bottom so the dots aren't clipped.
            val pad = 6.dp.toPx()
            val h = size.height - pad * 2

            drawLine(
                color = gridColor,
                start = Offset(0f, pad + h / 2f),
                end = Offset(w, pad + h / 2f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()))
            )

            fun xFor(date: LocalDate): Float = w * (firstDate.daysUntil(date).toFloat() / totalDays.toFloat())
            fun yFor(weight: Double) = pad + h - ((weight - paddedMin) / (paddedMax - paddedMin) * h).toFloat()

            val line = Path().apply {
                points.forEachIndexed { i, (date, weight) ->
                    if (i == 0) moveTo(xFor(date), yFor(weight)) else lineTo(xFor(date), yFor(weight))
                }
            }
            val area = Path().apply {
                addPath(line)
                lineTo(xFor(lastDate), size.height)
                lineTo(xFor(firstDate), size.height)
                close()
            }
            drawPath(
                path = area,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0f)),
                    startY = 0f,
                    endY = size.height
                )
            )
            drawPath(
                path = line,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            points.forEachIndexed { i, (date, weight) ->
                drawCircle(
                    color = lineColor,
                    radius = if (i == points.lastIndex) 4.5.dp.toPx() else 2.5.dp.toPx(),
                    center = Offset(xFor(date), yFor(weight))
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                formatDayMonth(firstDate.toString()),
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.TextTertiary,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${minWeight.oneDecimal()} – ${maxWeight.oneDecimal()} kg",
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.TextTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1.4f)
            )
            Text(
                formatDayMonth(lastDate.toString()),
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.TextTertiary,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
