package com.asur.gymapp.ui

import com.asur.gymapp.core.cmToIn
import com.asur.gymapp.core.inToCm
import com.asur.gymapp.core.kgToLb
import com.asur.gymapp.core.lbToKg

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Weight in tenths on a single ruler: ticks every 0.1, long ticks every whole
 * unit with its number under it. It used to take two rulers (whole units, then
 * hundredths), and the second one started in the middle of the screen.
 */
@Composable
fun WeightPicker(weightKg: Double, onWeightKgChange: (Double) -> Unit) {
    var unit by remember { mutableStateOf("kg") }
    val kgRange = 300..2000   // 30.0 – 200.0 kg, in tenths
    val lbRange = 660..4400   // 66.0 – 440.0 lb, in tenths

    // Stable per-unit state, only re-seeded when the unit changes.
    var tenths by remember { mutableStateOf((weightKg * 10).roundToInt().coerceIn(kgRange.first, kgRange.last)) }

    fun switchUnit(newUnit: String) {
        if (newUnit == unit) return
        val current = tenths / 10.0
        val kg = if (unit == "kg") current else lbToKg(current)
        val converted = if (newUnit == "kg") kg else kgToLb(kg)
        val bounds = if (newUnit == "kg") kgRange else lbRange
        tenths = (converted * 10).roundToInt().coerceIn(bounds.first, bounds.last)
        unit = newUnit
        onWeightKgChange(if (unit == "kg") tenths / 10.0 else lbToKg(tenths / 10.0))
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        UnitSwitch(options = listOf("kg", "lb"), selected = unit, onSelect = ::switchUnit)
        Spacer(Modifier.height(Spacing.xxl))
        Text(
            buildAnnotatedString {
                append("${tenths / 10}")
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.displayMedium.fontSize)) {
                    append(".${tenths % 10}")
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.titleMedium.fontSize)) {
                    append(" $unit")
                }
            },
            style = MaterialTheme.typography.displayLarge
        )
        Spacer(Modifier.height(Spacing.xl))
        RulerBand {
            RulerPicker(
                range = if (unit == "kg") kgRange else lbRange,
                value = tenths,
                onValueChange = { v ->
                    tenths = v
                    onWeightKgChange(if (unit == "kg") v / 10.0 else lbToKg(v / 10.0))
                },
                majorStep = 10,
                labelStep = 10,
                labelFor = { "${it / 10}" },
                tickSpacing = 10.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        Text("Drag the ruler. Each small tick is 0.1 $unit.", style = MaterialTheme.typography.labelMedium, color = AppColors.TextTertiary)
    }
}

@Composable
fun HeightPicker(heightCm: Double, onHeightCmChange: (Double) -> Unit) {
    var unit by remember { mutableStateOf("cm") }

    var cmValue by remember { mutableStateOf(heightCm.toInt().coerceIn(100, 220)) }
    var feetValue by remember { mutableStateOf((cmToIn(heightCm).toInt() / 12).coerceIn(3, 8)) }
    var inchValue by remember { mutableStateOf((cmToIn(heightCm).toInt() % 12).coerceIn(0, 11)) }

    fun switchUnit(newUnit: String) {
        if (newUnit == unit) return
        if (newUnit == "cm") {
            val totalIn = feetValue * 12 + inchValue
            cmValue = inToCm(totalIn.toDouble()).toInt().coerceIn(100, 220)
            onHeightCmChange(cmValue.toDouble())
        } else {
            val totalIn = cmToIn(cmValue.toDouble()).toInt()
            feetValue = (totalIn / 12).coerceIn(3, 8)
            inchValue = (totalIn % 12).coerceIn(0, 11)
            onHeightCmChange(inToCm((feetValue * 12 + inchValue).toDouble()))
        }
        unit = newUnit
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        UnitSwitch(options = listOf("cm", "ft/in"), selected = if (unit == "cm") "cm" else "ft/in", onSelect = { switchUnit(if (it == "cm") "cm" else "ftin") })
        Spacer(Modifier.height(Spacing.xxl))

        if (unit == "cm") {
            Text(
                buildAnnotatedString {
                    append("$cmValue")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = MaterialTheme.typography.titleMedium.fontSize)) {
                        append(" cm")
                    }
                },
                style = MaterialTheme.typography.displayLarge
            )
            Spacer(Modifier.height(Spacing.xl))
            RulerBand {
                RulerPicker(
                    range = 100..220,
                    value = cmValue,
                    onValueChange = { cmValue = it; onHeightCmChange(it.toDouble()) },
                    majorStep = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            Text("$feetValue′ $inchValue″", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(Spacing.xl))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("FEET", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(Spacing.xs))
                    RulerBand {
                        RulerPicker(
                            range = 3..8,
                            value = feetValue,
                            onValueChange = { newFeet ->
                                feetValue = newFeet
                                onHeightCmChange(inToCm((newFeet * 12 + inchValue).toDouble()))
                            },
                            majorStep = 1,
                            tickSpacing = 24.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("INCHES", style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(Spacing.xs))
                    RulerBand {
                        RulerPicker(
                            range = 0..11,
                            value = inchValue,
                            onValueChange = { newIn ->
                                inchValue = newIn
                                onHeightCmChange(inToCm((feetValue * 12 + newIn).toDouble()))
                            },
                            majorStep = 3,
                            tickSpacing = 16.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/** The tinted strip the ruler sits on. */
@Composable
private fun RulerBand(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(Radius.card)
    Box(
        modifier = Modifier.fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(vertical = Spacing.md)
    ) {
        content()
    }
}

/** Two-option unit switch, styled like the app's other segmented controls. */
@Composable
fun UnitSwitch(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier.width(170.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, AppColors.Divider, shape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                modifier = Modifier.weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (active) AppColors.AccentContainer else Color.Transparent)
                    .clickable { onSelect(option) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
