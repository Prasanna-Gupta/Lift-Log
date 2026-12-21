package com.asur.gymapp.profile

import com.asur.gymapp.core.logDateForNow
import com.asur.gymapp.ui.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlinx.datetime.*

private val Gap = 4.dp
private val dayLabels = listOf("M", "", "W", "", "F", "", "")

/**
 * Twelve weeks of training days, Monday on top. The cells stretch to fill the
 * card's width (they used to be a fixed 16dp, leaving a gap on the right) and
 * stay square.
 */
@Composable
fun StreakHeatmap(activeDates: Set<String>, weeks: Int = 12) {
    // Same day boundary as the logs themselves (04:00 IST), so a set logged
    // at 01:00 lights up the cell the streak counted it on.
    val today = remember { LocalDate.parse(logDateForNow()) }
    val gridEnd = today.plus(7 - today.dayOfWeek.isoDayNumber, DateTimeUnit.DAY)
    val gridStart = gridEnd.minus(weeks * 7 - 1, DateTimeUnit.DAY)

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Gap)) {
        repeat(7) { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    dayLabels[row],
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(12.dp)
                )
                repeat(weeks) { col ->
                    val date = gridStart.plus(col * 7 + row, DateTimeUnit.DAY)
                    val isFuture = date > today
                    val isActive = activeDates.contains(date.toString())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                // Empty days are a soft violet, not grey, so they sit
                                // well on the streak card's tinted background.
                                when {
                                    isActive -> AppColors.HeatFull
                                    isFuture -> AppColors.AccentContainer.copy(alpha = 0.25f)
                                    else -> AppColors.AccentContainer.copy(alpha = 0.7f)
                                }
                            )
                    )
                }
            }
        }
    }
}
