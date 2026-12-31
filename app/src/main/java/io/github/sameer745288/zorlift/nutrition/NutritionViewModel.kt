package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.budget.BudgetSource
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.mealDay
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.meals.now
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class NutritionState(
    /** Null when there are none. */
    val targets: DailyTargets?,
    val total: FoodTotal,
    /** What is on the plan for today and not eaten yet. */
    val planned: List<PlannedDish>,
    /** Only in the evening, and with a budget. */
    val idea: DinnerIdea?,
    /** The latest comes first. */
    val meals: List<EatenMeal>,
    /** Not to someone who is too young for them. */
    val offersTargets: Boolean,
    val undoable: FoodChange?,
    val changeFailed: Boolean,
)

data class PlannedDish(
    val planned: PlannedMeal,
    /** Null when it is not known. */
    val paise: Int?,
)

data class EatenMeal(
    val meal: Meal,
    val names: List<String>,
    val total: FoodTotal,
)

@HiltViewModel
class NutritionViewModel
    @Inject
    constructor(
        diary: FoodDiaryRepository,
        plan: MealPlanRepository,
        source: BudgetSource,
        settings: SettingsRepository,
        private val log: FoodLog,
        clock: Clock,
        work: CoroutineDispatcher,
    ) : ViewModel() {
        private val changeFailed = MutableStateFlow(false)
        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<NutritionState?> =
            combine(
                plan.now(diary, clock),
                source.now,
                settings.bodyAnswers,
                log.undoable,
                changeFailed,
            ) { (today, planned, entries), money, answers, undoable, changeFailed ->
                val now = money.targets.on(today)
                val age = answers.age?.yearsOn(today)
                val day = mealDay(today, planned.filter { it.date == today }, entries)
                NutritionState(
                    targets = now,
                    total = entries.total(),
                    planned = day.stillPlanned.map { PlannedDish(it, money.prices.costOf(it.dish)) },
                    idea = if (clock.isEvening()) money.dinnerIdea(day) else null,
                    meals =
                        entries
                            .groupBy { it.meal }
                            .map { (meal, eaten) -> EatenMeal(meal, eaten.map { it.name }.distinct(), eaten.total()) }
                            .sortedByDescending { it.meal },
                    offersTargets = now == null && (age == null || age >= DailyTargets.LOWEST_AGE),
                    undoable = undoable,
                    changeFailed = changeFailed,
                )
            }.flowOn(work).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun eat(planned: PlannedMeal) {
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                changeFailed.value = !log.eat(planned)
                isSaving = false
            }
        }

        fun undo() {
            viewModelScope.launch { changeFailed.value = !log.undo() }
        }

        fun forgetUndo() = log.forget()
    }
