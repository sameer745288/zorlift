package io.github.sameer745288.zorlift.shopping

import io.github.sameer745288.zorlift.budget.PriceBook
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.PriceList
import io.github.sameer745288.zorlift.domain.food.Recipe
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.ShoppingItems
import io.github.sameer745288.zorlift.domain.food.isOver
import io.github.sameer745288.zorlift.domain.food.shoppingItems
import io.github.sameer745288.zorlift.domain.food.stillToEat
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Everything that a shopping list is worked out from. */
data class ShoppingNow(
    val today: LocalDate,
    val kitchen: Kitchen,
    val foods: List<Food>,
    /** Also removed ones that are still on the plan. */
    val recipes: List<Recipe>,
    /** From today on, or from the day of the list when that is earlier. */
    val planned: List<PlannedMeal>,
    /** Of the same days. */
    val entries: List<FoodEntry>,
    val prices: PriceList,
) {
    val stillToEat: List<PlannedMeal> get() = planned.stillToEat(today, entries)

    val isListOver: Boolean get() = kitchen.list?.isOver(today) == true

    fun itemsOf(kitchen: Kitchen): ShoppingItems = kitchen.shoppingItems(foods, recipes, today)
}

class ShoppingSource
    @Inject
    constructor(
        private val kitchen: KitchenRepository,
        private val foods: FoodRepository,
        private val recipes: RecipeRepository,
        private val plan: MealPlanRepository,
        private val diary: FoodDiaryRepository,
        private val book: PriceBook,
        private val clock: Clock,
    ) {
        /** Looks at the clock each time that a screen comes back, because it may be another day. */
        @OptIn(ExperimentalCoroutinesApi::class)
        val now: Flow<ShoppingNow> =
            flow {
                val today = clock.localTime().toLocalDate()
                val firstDay = kitchen.kitchen.map { minOf(it.list?.madeOn ?: today, today) }.distinctUntilChanged()
                emitAll(firstDay.flatMapLatest { since(it, today) })
            }

        private fun since(
            firstDay: LocalDate,
            today: LocalDate,
        ): Flow<ShoppingNow> =
            combine(
                combine(kitchen.kitchen, book.now, ::Pair),
                foods.all.catch { emit(emptyList()) },
                recipes.all.catch { emit(emptyList()) },
                plan.since(firstDay),
                diary.since(firstDay),
            ) { (kitchen, prices), foods, recipes, planned, entries ->
                val onPlan = planned.flatMap { it.dish.parts }.filterIsInstance<MealPart.OfRecipe>().map { it.recipe }
                ShoppingNow(today, kitchen, foods, (recipes + onPlan).distinctBy { it.id }, planned, entries, prices)
            }
    }
