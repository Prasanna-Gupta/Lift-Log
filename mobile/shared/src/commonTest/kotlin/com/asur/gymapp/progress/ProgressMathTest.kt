package com.asur.gymapp.progress

import com.asur.gymapp.onboarding.previous

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The arithmetic behind the progress screen: estimated 1RM, and the week and
 * month boundaries that volume is bucketed into. An off-by-one in either
 * bucket silently moves a user's sets into the wrong bar.
 */
class ProgressMathTest {

    // -- Epley 1RM -----------------------------------------------------------

    @Test
    fun singleRepIsItsOwnMax() {
        // Epley at one rep would read 1.033x, which would quietly inflate every
        // heavy single, so the formula is skipped at and below one rep.
        assertEquals(100.0, estimated1RM(100.0, 1), 1e-9)
    }

    @Test
    fun zeroOrNegativeRepsFallBackToTheWeight() {
        // Unperformed or malformed sets must not produce a negative estimate.
        assertEquals(100.0, estimated1RM(100.0, 0), 1e-9)
        assertEquals(100.0, estimated1RM(100.0, -3), 1e-9)
    }

    @Test
    fun epleyMatchesKnownValues() {
        // 1RM = w * (1 + reps/30)
        assertEquals(116.666666, estimated1RM(100.0, 5), 1e-6)
        assertEquals(133.333333, estimated1RM(100.0, 10), 1e-6)
        assertEquals(66.0, estimated1RM(60.0, 3), 1e-9)
        // Thirty reps is exactly double the working weight.
        assertEquals(200.0, estimated1RM(100.0, 30), 1e-9)
    }

    @Test
    fun moreRepsAtTheSameWeightEstimateHigher() {
        val estimates = (1..12).map { estimated1RM(80.0, it) }
        assertEquals(estimates.sorted(), estimates, "the estimate must not go backwards")
        assertTrue(estimates.first() < estimates.last())
    }

    @Test
    fun zeroWeightEstimatesZero() {
        // A bodyweight set logged at 0 kg must not invent a load.
        assertEquals(0.0, estimated1RM(0.0, 10), 1e-9)
    }

    @Test
    fun aHeavyDoubleCanOutrankALightSet() {
        // The reason 1RM is tracked at all: 140x2 is a better lift than 100x8,
        // even though the second moves more total volume.
        assertTrue(estimated1RM(140.0, 2) > estimated1RM(100.0, 8))
    }

    // -- week bucketing (Monday-start) ---------------------------------------

    @Test
    fun everyDayOfAWeekMapsToItsMonday() {
        // 2026-03-02 is a Monday; 2026-03-08 is the Sunday that closes it.
        val monday = LocalDate(2026, 3, 2)
        for (dayOfMonth in 2..8) {
            assertEquals(
                monday, startOfWeek(LocalDate(2026, 3, dayOfMonth)),
                "2026-03-$dayOfMonth should bucket into the week of 2026-03-02"
            )
        }
    }

    @Test
    fun theNextMondayStartsANewWeek() {
        assertEquals(LocalDate(2026, 3, 9), startOfWeek(LocalDate(2026, 3, 9)))
        assertEquals(
            LocalDate(2026, 3, 2), startOfWeek(LocalDate(2026, 3, 8)),
            "Sunday belongs to the week that began the previous Monday"
        )
    }

    @Test
    fun weeksSpanMonthAndYearBoundaries() {
        // 2026-01-01 is a Thursday, so its week began on 2025-12-29.
        assertEquals(LocalDate(2025, 12, 29), startOfWeek(LocalDate(2026, 1, 1)))
        // 2026-03-01 is a Sunday, so its week began in February.
        assertEquals(LocalDate(2026, 2, 23), startOfWeek(LocalDate(2026, 3, 1)))
    }

    @Test
    fun startOfWeekIsIdempotent() {
        val week = startOfWeek(LocalDate(2026, 7, 15))
        assertEquals(week, startOfWeek(week), "re-bucketing a Monday must not move it")
    }

    // -- month bucketing -----------------------------------------------------

    @Test
    fun anyDayMapsToTheFirstOfItsMonth() {
        assertEquals(LocalDate(2026, 3, 1), startOfMonth(LocalDate(2026, 3, 17)))
        assertEquals(LocalDate(2026, 3, 1), startOfMonth(LocalDate(2026, 3, 1)))
        assertEquals(LocalDate(2026, 3, 1), startOfMonth(LocalDate(2026, 3, 31)))
        assertEquals(LocalDate(2026, 12, 1), startOfMonth(LocalDate(2026, 12, 31)))
        // A leap day must land on 1 February, not spill into March.
        assertEquals(LocalDate(2024, 2, 1), startOfMonth(LocalDate(2024, 2, 29)))
    }
}
