package com.asur.gymapp.diet

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.UserProfileRow
import com.asur.gymapp.core.calculateTargets

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * dietTargetsFor decides whether the diet log shows progress bars or the
 * "complete your profile" prompt. A profile with one field missing, or a value
 * the app no longer recognises, must fall back to the prompt, not crash.
 */
class DietTargetsTest {

    private val today = LocalDate(2026, 12, 19)

    private val complete = UserProfileRow(
        id = "u1",
        height_cm = 180.0,
        date_of_birth = "2001-06-01", // 25 on the test date
        gender = "male",
        activity_level = "MODERATE",
        goal = "MAINTAIN",
    )

    @Test
    fun completeProfileGivesTheCalculatorsTargets() {
        val result = dietTargetsFor(complete, 80.0, today)
        val expected = calculateTargets(80.0, 180.0, 25, true, ActivityLevel.MODERATE, Goal.MAINTAIN)
        assertEquals(DietTargets.Ready(expected), result)
    }

    @Test
    fun ageIsTakenOnTheGivenDay() {
        // Birthday tomorrow: still 25 today, so the same as the 25-year-old case.
        val result = dietTargetsFor(complete.copy(date_of_birth = "2000-12-20"), 80.0, today)
        val expected = calculateTargets(80.0, 180.0, 25, true, ActivityLevel.MODERATE, Goal.MAINTAIN)
        assertEquals(DietTargets.Ready(expected), result)
    }

    @Test
    fun anyMissingFieldAsksToCompleteTheProfile() {
        val incomplete = listOf(
            complete.copy(height_cm = null),
            complete.copy(date_of_birth = null),
            complete.copy(gender = null),
            complete.copy(activity_level = null),
            complete.copy(goal = null),
        )
        for (profile in incomplete) {
            assertEquals(
                DietTargets.Unavailable("Complete your profile to see targets."),
                dietTargetsFor(profile, 80.0, today),
            )
        }
    }

    @Test
    fun noProfileOrNoWeightAsksToCompleteTheProfile() {
        assertIs<DietTargets.Unavailable>(dietTargetsFor(null, 80.0, today))
        assertIs<DietTargets.Unavailable>(dietTargetsFor(complete, null, today))
    }

    @Test
    fun unknownEnumValueIsReportedNotThrown() {
        val result = dietTargetsFor(complete.copy(goal = "RECOMP"), 80.0, today)
        assertIs<DietTargets.Unavailable>(result)
        assertTrue(result.message.startsWith("Could not calculate targets"))
    }

    @Test
    fun malformedDateOfBirthIsReportedNotThrown() {
        val result = dietTargetsFor(complete.copy(date_of_birth = "01/06/2001"), 80.0, today)
        assertIs<DietTargets.Unavailable>(result)
        assertTrue(result.message.startsWith("Could not calculate targets"))
    }

    @Test
    fun totalsTreatMissingFatAndFiberAsZero() {
        fun row(id: String, cal: Int, protein: Double, fat: Double?, fiber: Double?) =
            DietLogRow(id = id, user_id = "u1", date = "2026-12-19", calories = cal,
                protein_g = protein, fat_g = fat, fiber_g = fiber)

        val totals = DietTotals.of(
            listOf(
                row("a", 400, 30.0, 12.5, null),
                row("b", 250, 8.0, null, 4.0),
                row("c", 100, 2.5, 1.0, 1.5),
            )
        )
        assertEquals(DietTotals(750, 40.5, 13.5, 5.5), totals)
    }

    @Test
    fun noEntriesTotalZero() {
        assertEquals(DietTotals.Zero, DietTotals.of(emptyList()))
    }
}
