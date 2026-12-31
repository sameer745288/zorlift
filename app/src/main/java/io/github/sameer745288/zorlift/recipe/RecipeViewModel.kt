package io.github.sameer745288.zorlift.recipe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.budget.PriceBook
import io.github.sameer745288.zorlift.domain.food.CookingRepository
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.domain.food.hasAtHome
import io.github.sameer745288.zorlift.domain.food.totalCost
import io.github.sameer745288.zorlift.meals.PlanPlace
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
    /** The user left in the middle of it. */
    val isCooking: Boolean = false,
    /** The IDs of its foods that do not have to be bought. */
    val atHome: Set<String> = emptySet(),
    /** What one serving costs. Null when it is not known. */
    val paise: Int? = null,
    /** What is not at home, for all of the people. Null before the user has entered a price. */
    val toBuy: CostTotal? = null,
)

@HiltViewModel(assistedFactory = RecipeViewModel.Factory::class)
class RecipeViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: String,
        /** Null when the user did not come from a meal. */
        @Assisted private val forMeal: Meal?,
        /** Null when it is not opened to plan it. */
        @Assisted private val planFor: PlanPlace?,
        private val recipes: RecipeRepository,
        private val plan: MealPlanRepository,
        stove: CookingRepository,
        kitchen: KitchenRepository,
        book: PriceBook,
        private val log: FoodLog,
        private val clock: Clock,
        private val saved: SavedStateHandle,
    ) : ViewModel() {
        /** 0 until the user changes it. */
        private val people = saved.getStateFlow(PEOPLE, 0)
        private val changeFailed = MutableStateFlow(false)
        private val mutableIsDone = MutableStateFlow(false)
        private var isSaving = false

        /** A serving was added, or planned. */
        val isDone: StateFlow<Boolean> = mutableIsDone

        /** Null until it has been read. */
        val state: StateFlow<RecipeState?> =
            combine(
                recipes.all.catch { emit(emptyList()) },
                people,
                changeFailed,
                stove.current,
                combine(kitchen.kitchen, book.now, ::Pair),
            ) { all, chosenPeople, changeFailed, cooking, (kitchen, prices) ->
                val recipe = all.find { it.id == id }
                val people = chosenPeople.takeIf { it > 0 } ?: recipe?.servings ?: 1
                val today = clock.localTime().toLocalDate()
                val (atHome, toBuy) =
                    recipe?.ingredients.orEmpty().partition { kitchen.hasAtHome(it.food, today) }
                RecipeState(
                    recipe = recipe,
                    people = people,
                    meal = forMeal ?: recipe.usualMeal(clock),
                    changeFailed = changeFailed,
                    isCooking =
                        recipe != null && cooking?.recipeId == id &&
                            cooking.goesOn(recipe.steps.size, clock.instant()),
                    atHome = atHome.map { it.food.id }.toSet(),
                    paise = recipe?.let { prices.costOf(it) },
                    toBuy =
                        recipe?.takeIf { !prices.isEmpty }?.let {
                            toBuy
                                .map { prices.costOf(it.food, it.variant, recipe.gramsFor(it, people)) }
                                .totalCost()
                        },
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun cookFor(people: Int) {
            saved[PEOPLE] = people.coerceIn(Recipe.Servings)
        }

        fun changeSaved(isSaved: Boolean) {
            viewModelScope.launch { changeFailed.value = !recipes.changeSaved(id, isSaved) }
        }

        val isPlannedForToday: Boolean get() = planFor?.date == clock.localTime().toLocalDate()

        fun addServing() = finish { recipe, meal -> log.add(recipe, meal) }

        fun planServing() {
            val place = planFor ?: return
            finish { recipe, _ -> plan.plan(place.date, place.meal, SingleRecipe(recipe)) }
        }

        private fun finish(save: suspend (Recipe, Meal) -> Boolean) {
            val now = state.value ?: return
            val recipe = now.recipe ?: return
            if (isSaving || mutableIsDone.value) return
            isSaving = true
            viewModelScope.launch {
                val isSaved = save(recipe, now.meal)
                isSaving = false
                changeFailed.value = !isSaved
                mutableIsDone.value = isSaved
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(
                id: String,
                forMeal: Meal?,
                planFor: PlanPlace?,
            ): RecipeViewModel
        }

        private companion object {
            const val PEOPLE = "people"
        }
    }

/** The meal of this hour if the recipe suits it. */
internal fun Recipe?.usualMeal(clock: Clock): Meal {
    val next = Meal.at(clock.localTime().toLocalTime())
    val meals = this?.goodFor.orEmpty()
    return if (next in meals) next else meals.firstOrNull() ?: next
}
