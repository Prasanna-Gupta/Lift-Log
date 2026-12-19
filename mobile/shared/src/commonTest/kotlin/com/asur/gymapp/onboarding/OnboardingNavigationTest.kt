package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal

import kotlin.test.Test
import kotlin.test.assertEquals

/** Moving between steps, including the review screen's "tap a row to change it". */
class OnboardingNavigationTest {

    private fun atReview(): OnboardingViewModel {
        val vm = OnboardingViewModel(currentYear = 2026, save = {})
        vm.update { it.copy(gender = "male", activityLevel = ActivityLevel.MODERATE, goal = Goal.CUT) }
        repeat(OnboardingStep.entries.size) { vm.onNext() }
        assertEquals(OnboardingStep.REVIEW, vm.uiState.value.step)
        return vm
    }

    @Test
    fun editingFromReviewReturnsToReview() {
        val vm = atReview()
        vm.goTo(OnboardingStep.HEIGHT)
        assertEquals(OnboardingStep.HEIGHT, vm.uiState.value.step)
        vm.onNext()
        assertEquals(OnboardingStep.REVIEW, vm.uiState.value.step, "Continue goes straight back to the review")
    }

    @Test
    fun backCancelsTheShortcut() {
        val vm = atReview()
        vm.goTo(OnboardingStep.DOB)
        vm.onBack()
        assertEquals(OnboardingStep.HEIGHT, vm.uiState.value.step)
        vm.onNext()
        assertEquals(OnboardingStep.DOB, vm.uiState.value.step, "after Back, Continue walks forward normally")
    }

    @Test
    fun goToOnlyMovesBackwards() {
        val vm = OnboardingViewModel(currentYear = 2026, save = {})
        vm.goTo(OnboardingStep.REVIEW)
        assertEquals(OnboardingStep.WEIGHT, vm.uiState.value.step)
    }
}
