package com.asur.gymapp.profile

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.ageFromDob

import kotlinx.datetime.LocalDate
import kotlin.math.roundToInt

data class FeetInches(val feet: Int, val inches: Int)

/**
 * Rounds to the nearest whole inch first, then splits. The edit screen used to
 * take whole feet and round the leftover inches separately, so 182 cm (71.65
 * in) came out as 5' 12" instead of 6' 0".
 */
fun cmToFeetInches(cm: Double): FeetInches {
    val totalInches = (cm / 2.54).roundToInt().coerceAtLeast(0)
    return FeetInches(feet = totalInches / 12, inches = totalInches % 12)
}

fun feetInchesToCm(feet: Int, inches: Int): Double = (feet * 12 + inches) * 2.54

/** Null when the edit can be saved, otherwise the message to show. */
fun profileEditError(weightKg: Double?, heightCm: Double?, activity: ActivityLevel?, goal: Goal?): String? = when {
    weightKg == null || heightCm == null || activity == null || goal == null -> "Fill in every field before saving"
    weightKg < 20 || weightKg > 400 || heightCm < 90 || heightCm > 250 -> "Those numbers look off — check weight and height"
    else -> null
}

/**
 * The age shown on the profile, or "—". The screen parsed the date of birth
 * unguarded, so one malformed value in the database crashed the profile tab.
 */
fun ageLabel(dateOfBirth: String?, today: LocalDate): String {
    val dob = dateOfBirth?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return "—"
    return ageFromDob(dob, today).toString()
}

/** Up to two initials for the avatar placeholder: "Prasanna Gupta" -> "PG". */
fun initialsFor(name: String?): String {
    val words = name.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "?"
    val letters = if (words.size == 1) words[0].take(1) else "${words.first().first()}${words.last().first()}"
    return letters.uppercase()
}

/** The short name on an activity option: "Moderate". */
fun ActivityLevel.title(): String = when (this) {
    ActivityLevel.SEDENTARY -> "Sedentary"
    ActivityLevel.LIGHT -> "Light"
    ActivityLevel.MODERATE -> "Moderate"
    ActivityLevel.ACTIVE -> "Active"
    ActivityLevel.VERY_ACTIVE -> "Very active"
}

/** The line under an activity option: "3–5 days a week". */
fun ActivityLevel.detail(): String = when (this) {
    ActivityLevel.SEDENTARY -> "Little or no exercise"
    ActivityLevel.LIGHT -> "1–3 days a week"
    ActivityLevel.MODERATE -> "3–5 days a week"
    ActivityLevel.ACTIVE -> "6–7 days a week"
    ActivityLevel.VERY_ACTIVE -> "Physical job plus training"
}

/** The one-word goal for the three-way switch: "Cut", "Maintain", "Bulk". */
fun Goal.shortName(): String = when (this) {
    Goal.CUT -> "Cut"
    Goal.MAINTAIN -> "Maintain"
    Goal.BULK -> "Bulk"
}
