package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.budget.BudgetNow
import io.github.sameer745288.zorlift.budget.BudgetSource
import io.github.sameer745288.zorlift.budget.PAISE
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.domain.food.Dish
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.hasSoyaChunks
import io.github.sameer745288.zorlift.domain.food.mealDay
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.soaks
import io.github.sameer745288.zorlift.nutrition.kcal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class ChooseMealState(
    val today: LocalDate,
    /** Without the meal that is chosen here. Null without a target, or when a food of the day has no value. */
    val kcalLeft: Int?,
    /** The same for the budget. */
    val paiseLeft: Int?,
    /** Null when nothing is planned yet. */
    val planned: PlannedMeal?,
    val own: List<MealChoice>,
    val fromApp: List<MealChoice>,
)

data class MealChoice(
    val meal: SetMeal,
    val isPlanned: Boolean,
    /** Null when it is not known. */
    val paise: Int?,
    /** How much it takes the day over the budget. */
    val rupeesOver: Int?,
    val note: MealNote?,
)

/** Something to know before choosing it. It can still be chosen. */
enum class MealNote { SOYA_TWICE, SOAKED_LAST_NIGHT, SOAKS_THE_NIGHT_BEFORE }

@HiltViewModel(assistedFactory = ChooseMealViewModel.Factory::class)
class ChooseMealViewModel
    @AssistedInject
    constructor(
        @Assisted private val place: PlanPlace,
        source: BudgetSource,
        diary: FoodDiaryRepository,
        private val plan: MealPlanRepository,
        clock: Clock,
    ) : ViewModel() {
        private val _saveFailed = MutableStateFlow(false)
        val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

        private val _isDone = MutableStateFlow(false)

        /** Something was planned, or taken off the plan. */
        val isDone: StateFlow<Boolean> = _isDone.asStateFlow()

        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<ChooseMealState?> =
            combine(source.now, plan.now(diary, clock), ::choose)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        private fun choose(
            budget: BudgetNow,
            now: PlanNow,
        ): ChooseMealState {
            val planned = now.planned.find { it.date == place.date && it.meal == place.meal }
            val others = now.planned.filter { it.date == place.date && it != planned }
            val hasSoya = others.any { it.dish.hasSoyaChunks }
            val day = mealDay(place.date, others, now.entries)
            val total = day.total
            val paiseLeft =
                budget
                    .budgetOn(place.date)
                    .rupeesADay
                    ?.takeIf { !budget.prices.isEmpty && day.cost(budget.prices).withoutPrice == 0 }
                    ?.let { it * PAISE - day.cost(budget.prices).paise }
            val choices =
                budget.meals.filter { place.meal in it.goodFor }.map {
                    val paise = budget.prices.costOf(it)
                    MealChoice(
                        meal = it,
                        isPlanned = (planned?.dish as? SetMeal)?.id == it.id,
                        paise = paise,
                        rupeesOver =
                            paiseLeft?.let { left -> paise?.minus(left)?.toRupees() }?.takeIf { over -> over > 0 },
                        note =
                            when {
                                hasSoya && it.hasSoyaChunks -> MealNote.SOYA_TWICE
                                it.soaks.isEmpty() -> null
                                place.date == now.today -> MealNote.SOAKED_LAST_NIGHT
                                else -> MealNote.SOAKS_THE_NIGHT_BEFORE
                            },
                    )
                }
            return ChooseMealState(
                today = now.today,
                kcalLeft =
                    budget.targets
                        .on(place.date)
                        ?.kcal
                        ?.takeIf { total.withoutKcal == 0 }
                        ?.let { it - kcal(total.nutrition.kcalTenths ?: 0) },
                paiseLeft = paiseLeft,
                planned = planned,
                own = choices.filter { it.meal.isOwn },
                fromApp = choices.filterNot { it.meal.isOwn },
            )
        }

        fun choose(dish: Dish) = change { plan.plan(place.date, place.meal, dish) }

        fun leaveEmpty() {
            val planned = state.value?.planned ?: return
            change { plan.clear(listOf(planned.id)) }
        }

        private fun change(save: suspend () -> Boolean) {
            if (isSaving || isDone.value) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save()
                isSaving = false
                _saveFailed.value = !isSaved
                _isDone.value = isSaved
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(place: PlanPlace): ChooseMealViewModel
        }
    }
