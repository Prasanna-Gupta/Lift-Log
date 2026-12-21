package com.asur.gymapp.feed

import com.asur.gymapp.core.DietLogRow
import com.asur.gymapp.core.Exercise
import com.asur.gymapp.core.SetWithExercise
import com.asur.gymapp.core.UserProfileRow

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlin.coroutines.cancellation.CancellationException

/** What a feed detail screen can be showing. */
sealed interface DetailState<out T> {
    data object Loading : DetailState<Nothing>

    /** Deleted, or hidden from this user by row-level security. */
    data object NotFound : DetailState<Nothing>

    data class Failed(val message: String) : DetailState<Nothing>

    data class Loaded<T>(val value: T) : DetailState<T>
}

/** One exercise's card on the workout detail screen. */
data class ExerciseSets(
    val exerciseId: String,
    val name: String,
    val sets: List<SetWithExercise>,
)

/** Groups sets by exercise in the order the exercises first appear, sets in set order. */
fun groupWorkoutSets(sets: List<SetWithExercise>): List<ExerciseSets> =
    sets.groupBy { it.exercise_id }.map { (exerciseId, exerciseSets) ->
        ExerciseSets(
            exerciseId = exerciseId,
            name = exerciseSets.firstNotNullOfOrNull { it.exercises?.name } ?: "Exercise",
            // Sets without a number go last rather than first.
            sets = exerciseSets.sortedBy { it.set_number ?: Int.MAX_VALUE },
        )
    }

data class WorkoutDetail(
    val header: WorkoutDetailHeader,
    val owner: UserProfileRow?,
    val exercises: List<ExerciseSets>,
)

data class DietDetail(
    val log: DietLogRow,
    val owner: UserProfileRow?,
)

/**
 * Shared by the two feed detail ViewModels: loads one item by id, keeps it
 * across rotation, and reloads only when a different item is opened.
 *
 * One instance serves every item, rather than one ViewModel per id, so
 * opening many feed items doesn't leave a ViewModel behind for each of them.
 */
abstract class DetailViewModel<T>(private val fetch: suspend (String) -> T?) : ViewModel() {

    /** The item [state] belongs to, so a screen opened for another id never shows this one. */
    data class Shown<T>(val id: String?, val state: DetailState<T>)

    private val _uiState = MutableStateFlow(Shown<T>(id = null, state = DetailState.Loading))
    val uiState: StateFlow<Shown<T>> = _uiState.asStateFlow()

    private var job: Job? = null

    fun show(id: String) {
        val current = _uiState.value
        val alreadyShown = id == current.id &&
            (current.state is DetailState.Loaded || job?.isActive == true)
        if (alreadyShown) return
        load(id)
    }

    fun retry() {
        _uiState.value.id?.let(::load)
    }

    private fun load(id: String) {
        job?.cancel()
        _uiState.value = Shown(id, DetailState.Loading)
        job = viewModelScope.launch {
            val state: DetailState<T> = try {
                fetch(id)?.let { DetailState.Loaded(it) } ?: DetailState.NotFound
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // These fetches used to be uncaught: offline, opening a feed
                // item crashed the app.
                DetailState.Failed(e.message ?: "Check your connection and try again.")
            }
            _uiState.value = Shown(id, state)
        }
    }
}

class WorkoutDetailViewModel(
    fetch: suspend (String) -> WorkoutDetail? = { fetchFullWorkoutDetail(it) },
) : DetailViewModel<WorkoutDetail>(fetch)

class CardioDetailViewModel(
    fetch: suspend (String) -> CardioDetail? = { fetchFullCardioDetail(it) },
) : DetailViewModel<CardioDetail>(fetch)

class DietDetailViewModel(
    fetch: suspend (String) -> DietDetail? = { id -> fetchDietLogDetail(id)?.let { (log, owner) -> DietDetail(log, owner) } },
) : DetailViewModel<DietDetail>(fetch)

/**
 * The workout, its owner and its sets. The sets don't depend on the header,
 * so they load alongside it; the screen used to make the three calls one
 * after another.
 */
suspend fun fetchFullWorkoutDetail(workoutId: String): WorkoutDetail? = coroutineScope {
    val sets = async { fetchWorkoutSetsDetail(workoutId) }
    val (header, owner) = fetchWorkoutDetail(workoutId) ?: run {
        sets.cancel()
        return@coroutineScope null
    }
    WorkoutDetail(header, owner, groupWorkoutSets(sets.await()))
}

/**
 * The session, then its owner and their week alongside each other (both
 * need the session's user id and date first).
 */
suspend fun fetchFullCardioDetail(
    sessionId: String,
    fetchSession: suspend (String) -> CardioSessionRow? = ::fetchCardioSession,
    fetchOwner: suspend (String) -> UserProfileRow? = ::fetchUserProfile,
    fetchWeek: suspend (userId: String, from: String, to: String) -> List<CardioSessionRow> = ::fetchCardioSessionsBetween,
): CardioDetail? = coroutineScope {
    val session = fetchSession(sessionId) ?: return@coroutineScope null
    val monday = sessionDate(session)?.let(::weekStartOf)
    val owner = async { fetchOwner(session.user_id) }
    val week = async {
        if (monday == null) listOf(session)
        else fetchWeek(session.user_id, monday.toString(), monday.plus(DatePeriod(days = 6)).toString())
            // A session synced between the two reads still shows on its own screen.
            .let { rows -> if (rows.any { it.id == session.id }) rows else rows + session }
    }
    CardioDetail(session, owner.await(), week.await())
}
