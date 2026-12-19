package com.asur.gymapp.onboarding

import com.asur.gymapp.core.Goal
import com.asur.gymapp.profile.completeOnboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.WEIGHT,
    val answers: OnboardingAnswers,
    val saving: Boolean = false,
    val error: String? = null,
    /** Set once the details are saved. The screen reports it, then calls [OnboardingViewModel.onCompletionHandled]. */
    val completed: Boolean = false,
    /** Set when a review row sent the user back; Continue then returns to the review. */
    val editingFromReview: Boolean = false,
)

/**
 * Holds the onboarding answers across rotation. Before, turning the phone on
 * any step threw every answer away and sent the user back to the weight step.
 */
class OnboardingViewModel(
    private val currentYear: Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.year,
    private val save: suspend (OnboardingAnswers) -> Unit = { a ->
        completeOnboarding(
            weightKg = a.weightKg,
            heightCm = a.heightCm,
            dateOfBirth = a.dateOfBirth.toString(),
            gender = a.gender ?: error("Gender not chosen"),
            activityLevel = (a.activityLevel ?: error("Activity level not chosen")).name,
            goal = (a.goal ?: error("Goal not chosen")).name,
        )
    },
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState(answers = OnboardingAnswers.initial(currentYear)))
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    val yearOptions: List<Int> = OnboardingAnswers.yearOptions(currentYear)

    fun update(change: (OnboardingAnswers) -> OnboardingAnswers) {
        _uiState.update { it.copy(answers = change(it.answers)) }
    }

    fun onNext() {
        _uiState.update { state ->
            val next = if (state.editingFromReview) OnboardingStep.REVIEW else state.step.next()
            if (next != null && state.answers.canLeave(state.step)) state.copy(step = next, editingFromReview = false) else state
        }
    }

    /**
     * Jumps back to an earlier step from the review screen. Only backwards:
     * later steps may still need an answer.
     */
    fun goTo(step: OnboardingStep) {
        _uiState.update { state -> if (step.ordinal < state.step.ordinal) state.copy(step = step, error = null, editingFromReview = true) else state }
    }

    fun onBack() {
        _uiState.update { state -> state.step.previous()?.let { state.copy(step = it, error = null, editingFromReview = false) } ?: state }
    }

    fun onFinish() {
        val state = _uiState.value
        if (state.saving || !state.answers.isComplete) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                save(state.answers)
                _uiState.update { it.copy(saving = false, completed = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(saving = false, error = "Couldn't save your details. ${e.message}") }
            }
        }
    }

    /**
     * Starts the flow afresh once the app has moved on. The ViewModel outlives
     * the screen, so without this a different account signing in later in the
     * same session would find onboarding already marked done.
     */
    fun onCompletionHandled() {
        _uiState.value = OnboardingUiState(answers = OnboardingAnswers.initial(currentYear))
    }
}
