package io.github.sameer745288.zorlift.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.WeightTrend
import io.github.sameer745288.zorlift.domain.body.weightTrend
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.domain.planning.PlanRepository
import io.github.sameer745288.zorlift.domain.planning.PlannedWorkout
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.planning.nextUp
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseHistory
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.LiftRecord
import io.github.sameer745288.zorlift.domain.training.LiveWorkout
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import io.github.sameer745288.zorlift.domain.training.records
import io.github.sameer745288.zorlift.domain.training.upNext
import io.github.sameer745288.zorlift.domain.training.weekStart
import io.github.sameer745288.zorlift.nutrition.GLASS
import io.github.sameer745288.zorlift.nutrition.drink
import io.github.sameer745288.zorlift.nutrition.localTime
import io.github.sameer745288.zorlift.nutrition.today
import io.github.sameer745288.zorlift.workout.StartResult
import io.github.sameer745288.zorlift.workout.StartWorkout
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class HomeState(
    /** Null when the user did not say. */
    val name: String?,
    /** Until the first workout is saved. */
    val isFirstDay: Boolean,
    val hasPlan: Boolean,
    val now: Now,
    val week: List<Day>,
    val workoutsThisWeek: Int,
    /** Null before the first weigh-in. */
    val weight: WeightTrend?,
    val today: LocalDate,
    /** Null before the first record. */
    val latestRecord: LiftRecord? = null,
    /** Whether the user said what there is to train with. */
    val knowsEquipment: Boolean = false,
    /** Only on the first day. */
    val asksForBudget: Boolean = false,
    /** Only on the first day, and until something was logged once. */
    val asksForMeal: Boolean = false,
    val startFailed: Boolean = false,
    /** Null until it has been read. */
    val eating: Eating? = null,
)

/** What was eaten and drunk today. */
data class Eating(
    /** Null when there are none. */
    val targets: DailyTargets?,
    val total: FoodTotal,
    val waterMillilitres: Int,
    /** What was just added and can still be taken back. */
    val justDrunkMillilitres: Int,
    val waterFailed: Boolean,
) {
    /** Until then the first day only shows what there is to set up. */
    val hasStarted: Boolean get() = targets != null || total.nutrition.kcalTenths != 0 || waterMillilitres > 0
}

/** The one thing to do now. */
sealed interface Now {
    data class Continue(
        val name: String,
        val loggedSets: Int,
    ) : Now

    data class Start(
        val routine: RoutineSummary,
        /** Null when it is only a suggestion. */
        val plannedFor: LocalDate? = null,
    ) : Now

    /** Nothing is planned for today, or it is done. */
    data class Rest(
        val isDoneForToday: Boolean,
        /** Null when nothing is planned for the coming three weeks. */
        val next: PlannedWorkout?,
    ) : Now

    data object MakeRoutine : Now
}

data class Day(
    val date: LocalDate,
    val isDone: Boolean,
)

sealed interface HomeEvent {
    data object Started : HomeEvent

    /** A workout is still open, so ask about that one first. */
    data class AskAboutOpen(
        val wasClosed: Boolean,
    ) : HomeEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel
    @Inject
    constructor(
        settings: SettingsRepository,
        routines: RoutineRepository,
        workouts: WorkoutRepository,
        history: HistoryRepository,
        body: BodyRepository,
        equipment: EquipmentRepository,
        plans: PlanRepository,
        diary: FoodDiaryRepository,
        targets: TargetRepository,
        budgets: BudgetRepository,
        private val water: WaterRepository,
        private val startWorkout: StartWorkout,
        private val clock: Clock,
        work: CoroutineDispatcher,
        saved: SavedStateHandle,
    ) : ViewModel() {
        private val startFailed = MutableStateFlow(false)
        private val eventChannel = Channel<HomeEvent>(Channel.BUFFERED)
        private var isStarting = false

        /** The ids. One of them can be gone, because the page about water removes them too. */
        private val justDrunk = MutableStateFlow(emptyList<String>())
        private val waterFailed = MutableStateFlow(false)

        val events: Flow<HomeEvent> = eventChannel.receiveAsFlow()

        private val eating: Flow<Eating> =
            combine(
                diary.today(clock),
                targets.all,
                water.today(clock),
                justDrunk,
                waterFailed,
            ) { (today, entries), targets, drinks, justDrunk, waterFailed ->
                Eating(
                    targets = targets.on(today),
                    total = entries.total(),
                    waterMillilitres = drinks.sumOf { it.millilitres },
                    justDrunkMillilitres = drinks.filter { it.id in justDrunk }.sumOf { it.millilitres },
                    waterFailed = waterFailed,
                )
            }

        /** Whether a budget and a first meal are missing. Afterwards the diary of all years is not read for it. */
        private val missing: Flow<Pair<Boolean, Boolean>> =
            history.workouts
                .map { it.isEmpty() }
                .distinctUntilChanged()
                .flatMapLatest { isFirstDay ->
                    if (isFirstDay) {
                        combine(budgets.all, diary.since(LocalDate.ofEpochDay(0))) { budgets, eaten ->
                            budgets.all { it.budget.rupeesAMonth == null } to eaten.isEmpty()
                        }
                    } else {
                        flowOf(false to false)
                    }
                }

        /** Null until everything has been read. */
        val state: StateFlow<HomeState?> =
            combine(
                settings.name,
                routines.all.combine(plans.schedule, ::Pair),
                workouts.live,
                history.workouts,
                body.entries,
                ::home,
            ).combine(startFailed) { home, failed -> home.copy(startFailed = failed) }
                .combine(equipment.owned) { home, owned -> home.copy(knowsEquipment = owned != null) }
                .combine(missing) { home, (budget, meal) -> home.copy(asksForBudget = budget, asksForMeal = meal) }
                // Every set of every year is read for this, so the rest of the screen does not wait for it.
                .combine(
                    history.exercises
                        .map { it.latestRecord() }
                        .flowOn(work)
                        .onStart { emit(null) },
                ) { home, record ->
                    home.copy(latestRecord = record)
                }.combine(eating) { home, eating -> home.copy(eating = eating) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        init {
            // Only once for each time the app is opened. Going back to this screen does not ask again.
            if (saved.get<Boolean>(CHECKED) != true) {
                viewModelScope.launch {
                    if (workouts.live.first() != null) eventChannel.send(HomeEvent.AskAboutOpen(wasClosed = true))
                    saved[CHECKED] = true
                }
            }
        }

        fun start(routineId: String) {
            if (isStarting) return
            isStarting = true
            viewModelScope.launch {
                val result = startWorkout(routineId)
                startFailed.value = result == StartResult.NOT_SAVED
                if (result == StartResult.STARTED) eventChannel.send(HomeEvent.Started)
                if (result == StartResult.ALREADY_OPEN) eventChannel.send(HomeEvent.AskAboutOpen(wasClosed = false))
                isStarting = false
            }
        }

        /** One glass. Another one soon after it is taken back together with it. */
        fun drink() {
            viewModelScope.launch {
                val drink = water.drink(GLASS, clock)
                waterFailed.value = drink == null
                if (drink != null) justDrunk.update { it + drink.id }
            }
        }

        fun undoWater() {
            viewModelScope.launch {
                val there = water.today(clock).first().map { it.id }
                val left = justDrunk.value.filter { it in there && !water.delete(it) }
                waterFailed.value = left.isNotEmpty()
                justDrunk.value = left
            }
        }

        fun forgetWater() {
            justDrunk.value = emptyList()
        }

        private fun home(
            name: String?,
            choices: Pair<List<RoutineSummary>, Schedule>,
            live: LiveWorkout?,
            history: List<FinishedWorkout>,
            body: List<BodyEntry>,
        ): HomeState {
            val today = clock.instant().atZone(ZoneId.systemDefault()).toLocalDate()
            val monday = today.weekStart()
            val thisWeek = history.filter { it.date in monday..monday.plusDays(6) }
            return HomeState(
                name = name,
                isFirstDay = history.isEmpty(),
                hasPlan = choices.second.now(today) != null,
                now =
                    when {
                        live != null -> Now.Continue(live.routineName, live.loggedSets)
                        else -> now(choices.first, choices.second, history, today)
                    },
                week =
                    (0L..6L).map { days ->
                        val date = monday.plusDays(days)
                        Day(date, isDone = thisWeek.any { it.date == date })
                    },
                workoutsThisWeek = thisWeek.size,
                weight = body.weightTrend(today),
                today = today,
            )
        }

        private companion object {
            const val CHECKED = "checked"
        }
    }

private fun now(
    routines: List<RoutineSummary>,
    schedule: Schedule,
    history: List<FinishedWorkout>,
    today: LocalDate,
): Now {
    if (schedule.now(today) == null) return routines.upNext()?.let { Now.Start(it) } ?: Now.MakeRoutine
    val next = schedule.nextUp(history, today)
    val routine = routines.firstOrNull { it.id == next?.routine?.id }
    // The very first workout does not have to wait for its day.
    return if (routine != null && next != null && (next.date == today || history.isEmpty())) {
        Now.Start(routine, plannedFor = next.date)
    } else {
        Now.Rest(isDoneForToday = history.any { it.date == today }, next)
    }
}

private fun List<ExerciseHistory>.latestRecord(): LiftRecord? =
    mapNotNull { it.records().lastOrNull() }.maxByOrNull { it.best.date }
