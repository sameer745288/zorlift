package io.github.sameer745288.zorlift.budget

import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.PriceList
import io.github.sameer745288.zorlift.domain.food.PricesToEnter
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.diet
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.pricesToEnter
import io.github.sameer745288.zorlift.nutrition.localTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/** Everything that the pages about money are worked out from. */
data class BudgetNow(
    val today: LocalDate,
    val foods: List<Food>,
    val meals: List<SetMeal>,
    val prices: PriceList,
    val budget: FoodBudget,
) {
    /** Those that the user can eat. */
    val mealsToEat: List<SetMeal> get() = meals.filter { it.diet in budget.diet.diets }

    val toEnter: PricesToEnter by lazy { pricesToEnter(meals, budget.diet, foods, prices) }

    fun with(price: FoodPrice): BudgetNow = copy(prices = prices.with(price))
}

class BudgetSource
    @Inject
    constructor(
        private val foods: FoodRepository,
        private val meals: MealRepository,
        private val book: PriceBook,
        private val budgets: BudgetRepository,
        private val clock: Clock,
    ) {
        /** Looks at the clock each time that a screen comes back, because it may be another day. */
        val now: Flow<BudgetNow> =
            flow {
                val today = clock.localTime().toLocalDate()
                emitAll(
                    combine(
                        foods.all.catch { emit(emptyList()) },
                        meals.all.catch { emit(emptyList()) },
                        book.now,
                        budgets.all,
                    ) { foods, meals, prices, budgets ->
                        BudgetNow(today, foods, meals, prices, budgets.on(today) ?: FoodBudget())
                    },
                )
            }
    }
