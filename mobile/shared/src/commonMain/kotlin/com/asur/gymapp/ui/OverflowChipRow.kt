package com.asur.gymapp.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One line of chips that never wraps or squeezes: it shows as many items as
 * fit at their natural width, then a "+N" chip for the rest. If not even the
 * first item fits next to its "+N", that first item is shortened instead
 * (give its text maxLines = 1 and an ellipsis).
 *
 * A plain Row squeezes the last children to nothing, and their text then wraps
 * one letter per line, which made template cards grow an empty band at the
 * bottom.
 */
@Composable
fun <T> OverflowChipRow(
    items: List<T>,
    modifier: Modifier = Modifier,
    spacing: Dp = 6.dp,
    chip: @Composable (T) -> Unit,
    overflowChip: @Composable (hiddenCount: Int) -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val gap = spacing.roundToPx()
        val loose = Constraints(maxWidth = maxWidth)

        val natural = items.mapIndexed { i, item ->
            subcompose("chip$i") { chip(item) }.map { it.measure(loose) }
        }
        fun widthOf(index: Int) = natural[index].maxOfOrNull { it.width } ?: 0

        // How many fit, counting the room a "+N" chip needs when some are hidden.
        var shown = 0
        var used = 0
        var overflowWidth = 0
        for (i in items.indices) {
            val next = used + (if (shown > 0) gap else 0) + widthOf(i)
            val hiddenAfter = items.size - (i + 1)
            val needOverflow = if (hiddenAfter > 0) {
                subcompose("probe$i") { overflowChip(hiddenAfter) }
                    .maxOfOrNull { it.measure(loose).width }?.plus(gap) ?: 0
            } else 0
            if (next + needOverflow <= maxWidth) {
                shown = i + 1
                used = next
                overflowWidth = needOverflow
            } else break
        }

        val placeables = mutableListOf<Placeable>()
        if (shown == 0 && items.isNotEmpty()) {
            // Nothing fits whole: shorten the first one to leave room for "+N".
            val hidden = items.size - 1
            val overflow = if (hidden > 0) {
                subcompose("overflowSolo") { overflowChip(hidden) }.map { it.measure(loose) }
            } else emptyList()
            val overflowW = overflow.maxOfOrNull { it.width }?.plus(gap) ?: 0
            val firstMax = (maxWidth - overflowW).coerceAtLeast(0)
            placeables += subcompose("firstShort") { chip(items[0]) }
                .map { it.measure(Constraints(maxWidth = firstMax)) }
            placeables += overflow
        } else {
            for (i in 0 until shown) placeables += natural[i]
            val hidden = items.size - shown
            if (hidden > 0) {
                placeables += subcompose("overflow") { overflowChip(hidden) }.map { it.measure(loose) }
            }
        }

        val height = placeables.maxOfOrNull { it.height } ?: 0
        val width = placeables.sumOf { it.width } + gap * (placeables.size - 1).coerceAtLeast(0)
        layout(width.coerceIn(constraints.minWidth, maxWidth), height) {
            var x = 0
            placeables.forEach { p ->
                p.placeRelative(x, (height - p.height) / 2)
                x += p.width + gap
            }
        }
    }
}
