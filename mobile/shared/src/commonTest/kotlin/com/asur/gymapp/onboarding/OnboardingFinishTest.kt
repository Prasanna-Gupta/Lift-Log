package com.asur.gymapp.onboarding

import com.asur.gymapp.core.ActivityLevel
import com.asur.gymapp.core.Goal
import com.asur.gymapp.core.MainDispatcherTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Saving the answers at the end of onboarding. */
class OnboardingFinishTest : MainDispatcherTest() {

    private fun OnboardingViewModel.answerEverything() =
        update { it.copy(gender = "female", activityLevel = ActivityLevel.ACTIVE, goal = Goal.BULK) }

    @Test
    fun incompleteAnswersAreNotSaved() = runVmTest {
        var saves = 0
        val vm = OnboardingViewModel(currentYear = 2026, save = { saves++ })
        vm.onFinish()
        advanceUntilIdle()
        assertEquals(0, saves)
        assertFalse(vm.uiState.value.completed)
    }

    @Test
    fun finishingSavesTheAnswersOnce() = runVmTest {
        val gate = CompletableDeferred<Unit>()
        val saved = mutableListOf<OnboardingAnswers>()
        val vm = OnboardingViewModel(currentYear = 2026, save = { saved += it; gate.await() })
        vm.answerEverything()
        vm.onFinish()
        runCurrent()
        assertTrue(vm.uiState.value.saving)
        vm.onFinish()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, saved.size)
        assertEquals(Goal.BULK, saved.single().goal)
        assertTrue(vm.uiState.value.completed)
        assertFalse(vm.uiState.value.saving)
    }

    @Test
    fun aFailedSaveCanBeRetried() = runVmTest {
        var fail = true
        val vm = OnboardingViewModel(currentYear = 2026, save = { if (fail) throw IllegalStateException("offline") })
        vm.answerEverything()
        vm.onFinish()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        assertFalse(vm.uiState.value.completed)
        fail = false
        vm.onFinish()
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        assertTrue(vm.uiState.value.completed)
    }

    @Test
    fun handledCompletionStartsAfreshForTheNextAccount() = runVmTest {
        val vm = OnboardingViewModel(currentYear = 2026, save = {})
        vm.answerEverything()
        vm.onFinish()
        advanceUntilIdle()
        vm.onCompletionHandled()
        assertFalse(vm.uiState.value.completed)
        assertNull(vm.uiState.value.answers.goal)
    }
}
