package io.github.sameer745288.zorlift.budget

import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DatedBudget
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.DayWishes
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.MealSearch
import io.github.sameer745288.zorlift.domain.food.PriceList
import io.github.sameer745288.zorlift.domain.food.PricesToEnter
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.diet
import io.github.sameer745288.zorlift.domain.food.hasAtHome
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.food.pricesToEnter
import io.github.sameer745288.zorlift.domain.food.totalCost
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
    val budgets: List<DatedBudget>,
    val targets: List<DatedTargets>,
    val kitchen: Kitchen,
) {
    /** Before the user has set one it has no limit. */
    val budget: FoodBudget get() = budgetOn(today)

    fun budgetOn(date: LocalDate): FoodBudget = budgets.on(date) ?: FoodBudget()

    /** Of today's budget. Null without one, and when something in [eaten] has no price. */
    fun paiseLeft(eaten: List<FoodEntry>): Int? {
        val limit = budget.rupeesADay?.takeIf { !prices.isEmpty } ?: return null
        return eaten
            .map { it.paise }
            .totalCost()
            .takeIf { it.withoutPrice == 0 }
            ?.let { limit * PAISE - it.paise }
    }

    val foodsAtHome: Set<String> get() = foods.filter { kitchen.hasAtHome(it, today) }.map { it.id }.toSet()

    fun wishesOn(date: LocalDate): DayWishes {
        val targets = targets.on(date)
        return DayWishes(targets?.kcal, targets?.proteinGrams, budgetOn(date).rupeesADay)
    }

    /** Without a limit the prices do not matter. */
    fun searchFor(diet: DietFilter): MealSearch =
        MealSearch(meals, diet, prices.takeIf { budget.rupeesAMonth != null }, foodsAtHome, foods)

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
        private val targets: TargetRepository,
        private val kitchen: KitchenRepository,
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
                        combine(budgets.all, targets.all, ::Pair),
                        kitchen.kitchen,
                    ) { foods, meals, prices, (budgets, targets), kitchen ->
                        BudgetNow(today, foods, meals, prices, budgets, targets, kitchen)
                    },
                )
            }
    }
