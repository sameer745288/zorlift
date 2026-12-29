package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.FoodTotal
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.total
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock

data class LoggedMealState(
    /** Empty when the last one was taken away. */
    val foods: List<LoggedFood>,
    val total: FoodTotal,
    val undoable: FoodChange?,
    val undoFailed: Boolean,
)

data class LoggedFood(
    val entry: FoodEntry,
    /** Null when it is no food of the list. */
    val food: Food? = null,
    /** Null when it is no recipe, or one that is gone. */
    val recipe: Recipe? = null,
) {
    val variant: FoodVariant? get() = food?.variants?.find { it.id == entry.variantId }

    val diet: Diet? get() = food?.diet ?: recipe?.diet
}

/** Null when it is no food of the list. */
internal val FoodEntry.variantId: String? get() = (eaten as? Eaten.OfFood)?.variantId

private val FoodEntry.recipeId: String? get() = (eaten as? Eaten.OfRecipe)?.recipeId

/** One meal of today. */
@HiltViewModel(assistedFactory = LoggedMealViewModel.Factory::class)
class LoggedMealViewModel
    @AssistedInject
    constructor(
        @Assisted meal: Meal,
        diary: FoodDiaryRepository,
        foods: FoodRepository,
        recipes: RecipeRepository,
        private val log: FoodLog,
        clock: Clock,
    ) : ViewModel() {
        private val undoFailed = MutableStateFlow(false)

        /** Null until everything has been read. */
        val state: StateFlow<LoggedMealState?> =
            combine(
                diary.today(clock),
                // The entries have their own values, so the page also works without the lists.
                foods.all.catch { emit(emptyList()) },
                recipes.all.catch { emit(emptyList()) },
                log.undoable,
                undoFailed,
            ) { (_, entries), foods, recipes, undoable, undoFailed ->
                val eaten = entries.filter { it.meal == meal }
                LoggedMealState(
                    foods =
                        eaten.map { entry ->
                            LoggedFood(
                                entry = entry,
                                food = foods.withVariant(entry.variantId),
                                recipe = recipes.find { it.id == entry.recipeId },
                            )
                        },
                    total = eaten.total(),
                    undoable = undoable,
                    undoFailed = undoFailed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun undo() {
            viewModelScope.launch { undoFailed.value = !log.undo() }
        }

        fun forgetUndo() = log.forget()

        @AssistedFactory
        interface Factory {
            fun create(meal: Meal): LoggedMealViewModel
        }
    }

internal fun List<Food>.withVariant(id: String?): Food? = find { food -> food.variants.any { it.id == id } }
