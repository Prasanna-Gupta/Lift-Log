package com.asur.gymapp.diet

import com.asur.gymapp.core.FoodDetail
import com.asur.gymapp.core.FoodPortion

/**
 * Keeps what a decimal amount field can hold: digits and a single decimal
 * point, at most [maxLength] characters. The field used to accept "1.2.3",
 * which then failed to parse and showed the "greater than 0" error.
 */
fun sanitizeAmount(raw: String, maxLength: Int): String {
    var seenPoint = false
    return raw.filter { c ->
        when {
            c.isDigit() -> true
            c == '.' && !seenPoint -> { seenPoint = true; true }
            else -> false
        }
    }.take(maxLength)
}

/** The amount typed into a field, or null if it isn't a number above zero. */
fun parsePositiveAmount(text: String): Double? = text.toDoubleOrNull()?.takeIf { it > 0 }

/** "2" for whole numbers, "1.5" otherwise, for the entry's label. */
fun formatAmount(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

/**
 * Scales a food's per-100 g values to [grams]. Missing values count as zero,
 * and calories are truncated, as the screen always did.
 */
fun dietEntryFor(food: FoodDetail, grams: Double, label: String): NewDietEntry {
    val scale = grams / 100.0
    return NewDietEntry(
        calories = ((food.caloriesPer100g ?: 0.0) * scale).toInt(),
        proteinG = (food.proteinPer100g ?: 0.0) * scale,
        fatG = (food.fatPer100g ?: 0.0) * scale,
        fiberG = (food.fiberPer100g ?: 0.0) * scale,
        label = label,
    )
}

/** An entry for [quantity] of a preset portion, such as "Banana (2 × medium)". */
fun portionDietEntry(food: FoodDetail, portion: FoodPortion, quantity: Double): NewDietEntry =
    dietEntryFor(
        food,
        grams = portion.grams * quantity,
        label = "${food.description} (${formatAmount(quantity)} × ${portion.label})",
    )

/** An entry for a weight typed in directly, such as "Rice (150g)". */
fun gramsDietEntry(food: FoodDetail, grams: Double): NewDietEntry =
    dietEntryFor(food, grams, label = "${food.description} (${formatAmount(grams)}g)")

/**
 * Splits a saved label such as "Banana (2 × medium)" into the food name and
 * the portion, so the entry card can show them on two lines. Labels without a
 * trailing "(…)" come back whole, with no portion.
 */
fun splitEntryLabel(label: String?): Pair<String, String?> {
    val text = label?.trim().orEmpty()
    if (text.isEmpty()) return "Entry" to null
    val open = text.lastIndexOf(" (")
    if (!text.endsWith(")") || open <= 0) return text to null
    val portion = text.substring(open + 2, text.length - 1).trim()
    return text.substring(0, open) to portion.ifEmpty { null }
}

/**
 * The quantity after tapping − or + on the portion stepper. Steps by one, but
 * below one it goes to a half, so "½ cup" stays reachable; never below 0.5.
 */
fun stepQuantity(current: Double?, up: Boolean): Double {
    val q = current ?: 1.0
    return if (up) {
        if (q < 1.0) 1.0 else kotlin.math.floor(q) + 1.0
    } else {
        when {
            q > 1.0 -> kotlin.math.ceil(q) - 1.0
            else -> 0.5
        }
    }
}
