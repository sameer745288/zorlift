package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock

data class RecipeState(
    /** Null when it is not there any more. */
    val recipe: Recipe?,
    /** For how many the amounts are. */
    val people: Int,
    /** Where one serving goes. */
    val meal: Meal,
    val changeFailed: Boolean,
)

@HiltViewModel(assistedFactory = RecipeViewModel.Factory::class)
class RecipeViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        /** Null when the user did not come from a meal. */
        @Assisted private val forMeal: Meal?,
        private val recipes: RecipeRepository,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        /** 0 until the user changes it. */
        private val people = saved.getStateFlow(PEOPLE, 0)
        private val changeFailed = MutableStateFlow(false)
        private val mutableIsDone = MutableStateFlow(false)
        private var isSaving = false

        /** A serving was added. */
        val isDone: StateFlow<Boolean> = mutableIsDone

        /** Null until it has been read. */
        val state: StateFlow<RecipeState?> =
            combine(
                recipes.all.catch { emit(emptyList()) },
                people,
                changeFailed,
            ) { all, people, changeFailed ->
                val recipe = all.find { it.id == id }
                RecipeState(
                    recipe = recipe,
                    people = people.takeIf { it > 0 } ?: recipe?.servings ?: 1,
                    meal = forMeal ?: recipe.usualMeal(),
                    changeFailed = changeFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun cookFor(people: Int) {
            saved[PEOPLE] = people.coerceIn(Recipe.Servings)
        }

        fun changeSaved(isSaved: Boolean) {
            viewModelScope.launch { changeFailed.value = !recipes.changeSaved(id, isSaved) }
        }

        fun addServing() {
            val now = state.value ?: return
            val recipe = now.recipe ?: return
            if (isSaving || mutableIsDone.value) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = log.add(recipe, now.meal)
                isSaving = false
                changeFailed.value = !isSaved
                mutableIsDone.value = isSaved
            }
        }

        /** The meal of this hour if the recipe suits it. */
        private fun Recipe?.usualMeal(): Meal {
            val next = Meal.at(clock.localTime().toLocalTime())
            val meals = this?.goodFor.orEmpty()
            return if (next in meals) next else meals.firstOrNull() ?: next
        }

        @AssistedFactory
        interface Factory {
            fun create(
                id: String,
                forMeal: Meal?,
            ): RecipeViewModel
        }

        private companion object {
            const val PEOPLE = "people"
        }
    }
