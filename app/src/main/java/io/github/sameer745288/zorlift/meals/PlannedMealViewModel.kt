package io.github.sameer745288.zorlift.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.SoakNight
import io.github.sameer745288.zorlift.domain.food.isEaten
import io.github.sameer745288.zorlift.domain.food.soakOn
import io.github.sameer745288.zorlift.nutrition.FoodLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class PlannedMealState(
    val today: LocalDate,
    /** Null when it is no longer on the plan, or eaten. */
    val planned: PlannedMeal?,
    /** Null when there is nothing to soak, or when it is too late for it. */
    val soak: SoakNight?,
    /** The recipes that can be opened. A plan keeps the ones that were removed. */
    val recipeIds: Set<String>,
)

/** What is in a planned meal. */
@HiltViewModel(assistedFactory = PlannedMealViewModel.Factory::class)
class PlannedMealViewModel
    @AssistedInject
    constructor(
        @Assisted place: PlanPlace,
        diary: FoodDiaryRepository,
        recipes: RecipeRepository,
        private val plan: MealPlanRepository,
        private val log: FoodLog,
        clock: Clock,
    ) : ViewModel() {
        private val _changeFailed = MutableStateFlow(false)
        val changeFailed: StateFlow<Boolean> = _changeFailed.asStateFlow()

        private var isSaving = false

        /** Null until everything has been read. */
        val state: StateFlow<PlannedMealState?> =
            combine(
                plan.now(diary, clock),
                recipes.all.catch { emit(emptyList()) },
            ) { now, recipes ->
                val planned =
                    now.planned.find {
                        it.date == place.date && it.meal == place.meal && !it.isEaten(now.entries)
                    }
                PlannedMealState(
                    today = now.today,
                    planned = planned,
                    soak = listOfNotNull(planned).soakOn(place.date.minusDays(1))?.takeIf { it.night >= now.today },
                    recipeIds = recipes.mapTo(mutableSetOf()) { it.id },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun eat() = change { log.eat(it) }

        fun leaveEmpty() = change { plan.clear(listOf(it.id)) }

        private fun change(save: suspend (PlannedMeal) -> Boolean) {
            val planned = state.value?.planned ?: return
            if (isSaving) return
            isSaving = true
            viewModelScope.launch {
                _changeFailed.value = !save(planned)
                isSaving = false
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(place: PlanPlace): PlannedMealViewModel
        }
    }
