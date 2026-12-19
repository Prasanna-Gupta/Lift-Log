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
