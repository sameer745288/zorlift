package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.CookingRepository
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.StepTimer
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.workout.DOUBLE_TAP_MS
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant

data class CookState(
    val recipe: Recipe,
    val people: Int,
    /** Counted from 0. After the last one it is the number of steps. */
    val step: Int,
    /** Null when there is nothing to wait for in this step. */
    val timer: TimerState?,
    /** Of the other steps, as long as they are running or over. */
    val otherTimers: List<TimerState>,
    val meal: Meal,
    val saveFailed: Boolean,
) {
    val isFinished: Boolean get() = step >= recipe.steps.size
}

data class TimerState(
    /** Counted from 0. */
    val step: Int,
    val secondsLeft: Int,
    val phase: Phase,
) {
    enum class Phase { READY, RUNNING, PAUSED, OVER }
}

/** Goes through the steps of a recipe. Leaving keeps the step and the timers. */
@HiltViewModel(assistedFactory = CookViewModel.Factory::class)
class CookViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        @Assisted private val people: Int,
        /** Null when the user did not come from a meal. */
        @Assisted private val forMeal: Meal?,
        recipes: RecipeRepository,
        private val stove: CookingRepository,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        private val recipe = MutableStateFlow<Recipe?>(null)
        private val cooking = MutableStateFlow<Cooking?>(null)
        private val saveFailed = MutableStateFlow(false)
        private val mutableEnd = MutableStateFlow<CookEnd?>(null)
        private val timeIsUp = Channel<Unit>(Channel.CONFLATED)
        private var movedAt = Instant.MIN
        private var isSaving = false

        /** Once when a timer ends while the user can see it. */
        val alarms: Flow<Unit> = timeIsUp.receiveAsFlow()

        /** Null as long as the user is cooking. */
        val end: StateFlow<CookEnd?> = mutableEnd

        /** Null until it has been read. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val state: StateFlow<CookState?> =
            combine(
                recipe,
                cooking.flatMapLatest { it.everySecond() },
                saveFailed,
            ) { recipe, (cooking, now), saveFailed ->
                if (recipe == null || cooking == null) return@combine null
                CookState(
                    recipe = recipe,
                    people = cooking.people,
                    step = cooking.step,
                    timer = recipe.timer(cooking, cooking.step, now),
                    otherTimers =
                        (cooking.timers.keys - cooking.step)
                            .sorted()
                            .mapNotNull {
                                recipe.timer(
                                    cooking,
                                    it,
                                    now,
                                )
                            }.filter {
                                it.phase == TimerState.Phase.RUNNING || it.phase == TimerState.Phase.OVER
                            },
                    meal = forMeal ?: recipe.usualMeal(clock),
                    saveFailed = saveFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            viewModelScope.launch {
                val found =
                    recipes.all
                        .catch { emit(emptyList()) }
                        .first()
                        .find { it.id == id }
                if (found == null) {
                    mutableEnd.value = CookEnd.LEFT
                    return@launch
                }
                val before = stove.current.first()?.takeIf { it.recipeId == id }
                // After the last step there is only something to go back to when Android closed the app.
                val goesOn = before?.goesOn(found.steps.size, clock.instant()) == true || saved[IS_OPEN] ?: false
                saved[IS_OPEN] = true
                recipe.value = found
                change {
                    before?.takeIf { goesOn }?.copy(people = people)
                        ?: Cooking(id, people, step = 0, timers = emptyMap(), changedAt = clock.instant())
                }
            }
        }

        fun next() = move(1)

        /** Leaves at the first step. */
        fun previous() {
            if (cooking.value?.step == 0) mutableEnd.value = CookEnd.LEFT else move(-1)
        }

        fun open(step: Int) = change { it?.copy(step = step) }

        /** A double tap would skip a step without a word. */
        private fun move(steps: Int) {
            val now = clock.instant()
            if (now < movedAt.plusMillis(DOUBLE_TAP_MS)) return
            movedAt = now
            val last = recipe.value?.steps?.size ?: return
            change { it?.copy(step = (it.step + steps).coerceIn(0, last)) }
        }

        /** Starts the timer of this step, holds it, or puts it back when the time is up. */
        fun useTimer() {
            val timer = state.value?.timer ?: return
            val now = clock.instant()
            change {
                it?.copy(
                    timers =
                        when (timer.phase) {
                            TimerState.Phase.READY, TimerState.Phase.PAUSED -> {
                                it.timers +
                                    (timer.step to StepTimer.Running(now.plusSeconds(timer.secondsLeft.toLong())))
                            }

                            TimerState.Phase.RUNNING -> {
                                it.timers + (timer.step to StepTimer.Paused(timer.secondsLeft))
                            }

                            TimerState.Phase.OVER -> {
                                it.timers - timer.step
                            }
                        },
                )
            }
        }

        fun addServing() {
            val now = state.value ?: return
            finish(CookEnd.ADDED) { log.add(now.recipe, now.meal) }
        }

        fun close() = finish(CookEnd.LEFT) { true }

        private fun finish(
            end: CookEnd,
            save: suspend () -> Boolean,
        ) {
            if (isSaving || mutableEnd.value != null) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save()
                if (isSaved) stove.change(null)
                isSaving = false
                saveFailed.value = !isSaved
                if (isSaved) mutableEnd.value = end
            }
        }

        private fun change(edit: (Cooking?) -> Cooking?) {
            val new = edit(cooking.value)?.copy(changedAt = clock.instant()) ?: return
            cooking.value = new
            viewModelScope.launch { stove.change(new) }
        }

        private fun Cooking?.everySecond(): Flow<Pair<Cooking?, Instant>> =
            flow {
                val running =
                    this@everySecond
                        ?.timers
                        ?.values
                        ?.filterIsInstance<StepTimer.Running>()
                        .orEmpty()
                while (true) {
                    val now = clock.instant()
                    emit(this@everySecond to now)
                    val left = running.map { Duration.between(now, it.endsAt).toMillis() }.filter { it > 0 }
                    // Until the first of them shows another number.
                    delay(left.minOfOrNull { (it - 1) % 1_000 + 1 } ?: break)
                    val passed = Duration.between(now, clock.instant()).toMillis()
                    if (left.any { it <= passed }) timeIsUp.trySend(Unit)
                }
            }

        private fun Recipe.timer(
            cooking: Cooking,
            step: Int,
            now: Instant,
        ): TimerState? {
            val minutes = steps.getOrNull(step)?.minutes ?: return null
            val timer = cooking.timers[step] ?: return TimerState(step, minutes * 60, TimerState.Phase.READY)
            val left = timer.secondsLeft(now)
            val phase =
                when {
                    timer is StepTimer.Paused -> TimerState.Phase.PAUSED
                    left == 0 -> TimerState.Phase.OVER
                    else -> TimerState.Phase.RUNNING
                }
            return TimerState(step, left, phase)
        }

        @AssistedFactory
        interface Factory {
            fun create(
                id: String,
                people: Int,
                forMeal: Meal?,
            ): CookViewModel
        }

        private companion object {
            const val IS_OPEN = "is_open"
        }
    }

enum class CookEnd {
    /** Back to the recipe. */
    LEFT,

    /** A serving was added to a meal. */
    ADDED,
}
