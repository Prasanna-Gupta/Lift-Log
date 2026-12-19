package com.asur.gymapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun RulerPicker(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    majorStep: Int = 10,
    tickSpacing: Dp = 12.dp,
    height: Dp = 90.dp,
    majorTickHeight: Dp = 36.dp,
    minorTickHeight: Dp = 18.dp,
    showLabels: Boolean = true,
    /** Which values get a number under them. Defaults to every major tick. */
    labelStep: Int = majorStep,
    /** The number shown under a labelled tick, e.g. tenths shown as kilos. */
    labelFor: (Int) -> String = { "$it" },
) {
    val values = remember(range) { range.toList() }
    val listState = rememberLazyListState()
    val flingBehavior = rememberSnapFlingBehavior(listState)
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.height(height)) {
        val sidePadding = (maxWidth / 2) - (tickSpacing / 2)

        LaunchedEffect(value, range) {
            val idx = values.indexOf(value).coerceAtLeast(0)
            if (listState.firstVisibleItemIndex != idx) {
                listState.scrollToItem(idx)
            }
        }

        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }
                .collect { scrolling ->
                    if (!scrolling) {
                        val tickPx = with(density) { tickSpacing.toPx() }
                        val offsetItems = if (listState.firstVisibleItemScrollOffset / tickPx > 0.5f) 1 else 0
                        val idx = (listState.firstVisibleItemIndex + offsetItems).coerceIn(0, values.size - 1)
                        val newValue = values[idx]
                        if (newValue != value) onValueChange(newValue)
                    }
                }
        }

        LazyRow(
            state = listState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(horizontal = sidePadding),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(values) { _, v ->
                val isMajor = v % majorStep == 0
                val isLabelled = v % labelStep == 0
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.width(tickSpacing).fillMaxHeight()
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(if (isMajor) majorTickHeight else minorTickHeight)
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (isMajor) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline)
                    )
                    if (showLabels) {
                        Spacer(Modifier.height(6.dp))
                        // Wider than the tick slot and centred on it, on one line.
                        // In the 12dp slot, "160" used to wrap to "16" over "0".
                        Text(
                            text = if (isLabelled) labelFor(v) else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = AppColors.TextTertiary,
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.requiredWidth(48.dp)
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(2.dp))
                .width(3.dp)
                .height(majorTickHeight + 4.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}
