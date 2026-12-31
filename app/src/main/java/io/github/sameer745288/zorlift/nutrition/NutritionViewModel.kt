package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.isEaten
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.total
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.meals.now
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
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
    val planned: List<PlannedMeal>,
    /** The latest comes first. */
    val meals: List<EatenMeal>,
    /** Not to someone who is too young for them. */
    val offersTargets: Boolean,
    val undoable: FoodChange?,
    val changeFailed: Boolean,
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
        targets: TargetRepository,
        settings: SettingsRepository,
        private val log: FoodLog,
        clock: Clock,
    ) : ViewModel() {
        private val changeFailed = MutableStateFlow(false)
        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<NutritionState?> =
            combine(
                plan.now(diary, clock),
                targets.all,
                settings.bodyAnswers,
                log.undoable,
                changeFailed,
            ) { (today, planned, entries), targets, answers, undoable, changeFailed ->
                val now = targets.on(today)
                val age = answers.age?.yearsOn(today)
                NutritionState(
                    targets = now,
                    total = entries.total(),
                    planned = planned.filter { it.date == today && !it.isEaten(entries) },
                    meals =
                        entries
                            .groupBy { it.meal }
                            .map { (meal, eaten) -> EatenMeal(meal, eaten.map { it.name }.distinct(), eaten.total()) }
                            .sortedByDescending { it.meal },
                    offersTargets = now == null && (age == null || age >= DailyTargets.LOWEST_AGE),
                    undoable = undoable,
                    changeFailed = changeFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
