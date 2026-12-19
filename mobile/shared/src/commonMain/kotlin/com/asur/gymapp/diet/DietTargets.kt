package com.asur.gymapp.diet

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.NutritionTargets
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.ageFromDob
import com.asur.gymapp.core.calculateTargets

import kotlinx.datetime.LocalDate

/** What the progress card can show for targets. */
sealed interface DietTargets {
    data class Ready(val targets: NutritionTargets) : DietTargets

    data class Unavailable(val message: String) : DietTargets
}

/**
 * Turns a profile and a body weight into nutrition targets, or a reason why
 * not. Pure, so it can be tested without a network: the screen used to do this
 * inline, with the network calls in the middle of it.
 */
fun dietTargetsFor(profile: UserProfileRow?, weightKg: Double?, today: LocalDate): DietTargets {
    val heightCm = profile?.height_cm
    val dob = profile?.date_of_birth
    val gender = profile?.gender
    val activity = profile?.activity_level
    val goal = profile?.goal
    if (weightKg == null || heightCm == null || dob == null || gender == null ||
        activity == null || goal == null
    ) {
        return DietTargets.Unavailable("Complete your profile to see targets.")
    }
    return try {
        DietTargets.Ready(
            calculateTargets(
                weightKg = weightKg,
                heightCm = heightCm,
                age = ageFromDob(LocalDate.parse(dob), today),
                isMale = gender == "male",
                activityLevel = ActivityLevel.valueOf(activity),
                goal = Goal.valueOf(goal),
            )
        )
    } catch (e: IllegalArgumentException) {
        // A malformed date or an enum name the app no longer knows.
        DietTargets.Unavailable("Could not calculate targets: ${e.message}")
    }
}

/** Sums for the progress card. Fat and fiber are optional per entry. */
data class DietTotals(
    val calories: Int,
    val proteinG: Double,
    val fatG: Double,
    val fiberG: Double,
) {
    companion object {
        val Zero = DietTotals(0, 0.0, 0.0, 0.0)

        fun of(entries: List<DietLogRow>) = DietTotals(
            calories = entries.sumOf { it.calories },
            proteinG = entries.sumOf { it.protein_g },
            fatG = entries.sumOf { it.fat_g ?: 0.0 },
            fiberG = entries.sumOf { it.fiber_g ?: 0.0 },
        )
    }
}
