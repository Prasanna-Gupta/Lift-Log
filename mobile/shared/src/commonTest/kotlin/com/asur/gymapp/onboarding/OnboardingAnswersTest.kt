package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Onboarding is the only place a date of birth, gender, activity level and
 * goal are collected, and every target in the app is calculated from them.
 * An impossible date here used to be one recomposition away from a crash.
 */
class OnboardingAnswersTest {

    private val base = OnboardingAnswers.initial(currentYear = 2026)

    @Test
    fun startsAt25() {
        assertEquals(2001, base.dobYear)
        // Mid-June, so both date wheels open with options above and below.
        assertEquals(LocalDate(2001, 6, 15), base.dateOfBirth)
    }

    @Test
    fun movingTo30DayMonthClampsThe31st() {
        val a = base.withDobDay(31).withDobMonth(3) // April
        assertEquals(30, a.dobDay)
        assertEquals(LocalDate(2001, 4, 30), a.dateOfBirth)
    }

    @Test
    fun februaryFollowsLeapYears() {
        val leap = base.withDobYear(2000).withDobDay(31).withDobMonth(1)
        assertEquals(29, leap.dobDay, "2000 is a leap year: divisible by 400")

        val notLeap = leap.withDobYear(1900)
        assertEquals(28, notLeap.dobDay, "1900 is not: divisible by 100 but not 400")
        assertEquals(LocalDate(1900, 2, 28), notLeap.dateOfBirth)
    }

    @Test
    fun clampedDayIsNotRestoredWhenTheMonthWidensAgain() {
        // The wheel shows what's stored, so the 31st doesn't come back by itself.
        val a = base.withDobDay(31).withDobMonth(1).withDobMonth(0)
        assertEquals(28, a.dobDay)
    }

    @Test
    fun dayIsKeptInRange() {
        assertEquals(1, base.withDobDay(0).dobDay)
        assertEquals(31, base.withDobMonth(0).withDobDay(40).dobDay)
        assertEquals(30, base.withDobDay(40).dobDay, "June has 30 days")
    }

    @Test
    fun choiceStepsNeedAnAnswer() {
        assertFalse(base.canLeave(OnboardingStep.GENDER))
        assertFalse(base.canLeave(OnboardingStep.ACTIVITY))
        assertFalse(base.canLeave(OnboardingStep.GOAL))
        assertTrue(base.canLeave(OnboardingStep.WEIGHT))
        assertTrue(base.canLeave(OnboardingStep.DOB))

        val answered = base.copy(gender = "female", activityLevel = ActivityLevel.LIGHT, goal = Goal.CUT)
        assertTrue(answered.canLeave(OnboardingStep.GENDER))
        assertTrue(answered.canLeave(OnboardingStep.GOAL))
        assertTrue(answered.isComplete)
        assertFalse(base.isComplete)
    }

    @Test
    fun stepsRunInOrderAndStopAtTheEnds() {
        assertEquals(OnboardingStep.HEIGHT, OnboardingStep.WEIGHT.next())
        assertEquals(OnboardingStep.REVIEW, OnboardingStep.GOAL.next())
        assertNull(OnboardingStep.REVIEW.next())
        assertNull(OnboardingStep.WEIGHT.previous())
        assertEquals(OnboardingStep.GOAL, OnboardingStep.REVIEW.previous())
    }

    @Test
    fun yearWheelCoversAges10To100NewestFirst() {
        val years = OnboardingAnswers.yearOptions(2026)
        assertEquals(2016, years.first())
        assertEquals(1926, years.last())
        assertEquals(91, years.size)
    }

    @Test
    fun targetsNeedEveryChoice() {
        val today = LocalDate(2026, 12, 20)
        assertNull(base.estimatedTargets(today))
        val done = base.copy(gender = "male", activityLevel = ActivityLevel.MODERATE, goal = Goal.MAINTAIN)
        val t = done.estimatedTargets(today)
        assertNotNull(t)
        assertEquals(t.maintenanceCalories, t.targetCalories, "maintain keeps maintenance calories")
    }
}
