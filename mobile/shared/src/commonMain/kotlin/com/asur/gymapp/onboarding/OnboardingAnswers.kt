package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal

import kotlinx.datetime.LocalDate

enum class OnboardingStep { WEIGHT, HEIGHT, DOB, GENDER, ACTIVITY, GOAL, REVIEW }

fun daysInMonth(monthIndex: Int, year: Int): Int = when (monthIndex) {
    1 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
    3, 5, 8, 10 -> 30
    else -> 31
}

/**
 * Everything the onboarding flow collects. Pure, so the rules (date clamping,
 * which steps can be left) are testable without a screen.
 *
 * The month is zero-based, matching the wheel's index.
 */
data class OnboardingAnswers(
    val weightKg: Double = 70.0,
    val heightCm: Double = 170.0,
    val dobDay: Int = 1,
    val dobMonthIndex: Int = 0,
    val dobYear: Int,
    val gender: String? = null,
    val activityLevel: ActivityLevel? = null,
    val goal: Goal? = null,
) {
    /**
     * Always a real date. The day is clamped as the month or year changes, in
     * the same update, so "Feb 31" can't exist even for one frame. The screen
     * used to clamp in a LaunchedEffect, one recomposition late.
     */
    val dateOfBirth: LocalDate get() = LocalDate(dobYear, dobMonthIndex + 1, dobDay)

    fun withDobDay(day: Int) = copy(dobDay = day.coerceIn(1, daysInMonth(dobMonthIndex, dobYear)))

    fun withDobMonth(monthIndex: Int) =
        copy(dobMonthIndex = monthIndex, dobDay = dobDay.coerceAtMost(daysInMonth(monthIndex, dobYear)))

    fun withDobYear(year: Int) =
        copy(dobYear = year, dobDay = dobDay.coerceAtMost(daysInMonth(dobMonthIndex, year)))

    /** Whether "Next" is enabled on [step]. */
    fun canLeave(step: OnboardingStep): Boolean = when (step) {
        OnboardingStep.GENDER -> gender != null
        OnboardingStep.ACTIVITY -> activityLevel != null
        OnboardingStep.GOAL -> goal != null
        else -> true
    }

    val isComplete: Boolean get() = gender != null && activityLevel != null && goal != null

    companion object {
        /** Defaults to someone aged 25, as the screen always has. */
        fun initial(currentYear: Int) = OnboardingAnswers(dobYear = currentYear - 25)

        /** The years the wheel offers, newest first: ages 10 to 100. */
        fun yearOptions(currentYear: Int): List<Int> = ((currentYear - 100)..(currentYear - 10)).toList().reversed()
    }
}

fun OnboardingStep.next(): OnboardingStep? = OnboardingStep.entries.getOrNull(ordinal + 1)

fun OnboardingStep.previous(): OnboardingStep? = OnboardingStep.entries.getOrNull(ordinal - 1)
