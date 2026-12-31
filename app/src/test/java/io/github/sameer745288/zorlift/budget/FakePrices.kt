package io.github.sameer745288.zorlift.budget

import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DatedBudget
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.FoodRepository
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.PriceRepository
import io.github.sameer745288.zorlift.domain.food.RecipeRepository
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.gramsOf
import io.github.sameer745288.zorlift.domain.food.saleUnit
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.recipe.FakeRecipeRepository
import io.github.sameer745288.zorlift.shopping.FakeKitchenRepository
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Clock
import java.time.LocalDate

class FakePriceRepository(
    vararg prices: FoodPrice,
) : PriceRepository {
    var canSave = true

    override val all = MutableStateFlow(prices.toList())

    override suspend fun save(prices: List<FoodPrice>): Boolean {
        val days = prices.map { it.foodId to it.since }
        if (canSave) {
            all.value =
                (all.value.filterNot { (it.foodId to it.since) in days } + prices).sortedBy { it.since }
        }
        return canSave
    }

    override suspend fun remove(foodId: String): Boolean {
        val isThere = all.value.any { it.foodId == foodId }
        if (canSave) all.value = all.value.filterNot { it.foodId == foodId }
        return canSave && isThere
    }
}

class FakeBudgetRepository(
    private val today: LocalDate,
    budget: FoodBudget? = null,
) : BudgetRepository {
    var canSave = true

    override val all = MutableStateFlow(listOfNotNull(budget?.let { DatedBudget(today, it) }))

    override suspend fun change(budget: FoodBudget): Boolean {
        if (canSave) all.value = all.value.filterNot { it.since == today } + DatedBudget(today, budget)
        return canSave
    }
}

/** For a kilo, a litre or a piece. */
internal fun Food.price(
    rupees: Int,
    since: LocalDate = LocalDate.EPOCH,
    amount: Int = 1_000,
) = FoodPrice(id, since, rupees * 100, saleUnit, amount, gramsOf(amount))

internal fun priceBook(
    diary: FoodDiaryRepository,
    clock: Clock,
    prices: PriceRepository = FakePriceRepository(),
    foods: FoodRepository = FakeFoodRepository(),
    recipes: RecipeRepository = FakeRecipeRepository(),
) = PriceBook(foods, recipes, prices, diary, clock)

internal fun budgetSource(
    foods: FoodRepository,
    meals: MealRepository,
    book: PriceBook,
    clock: Clock,
    budgets: BudgetRepository = FakeBudgetRepository(LocalDate.EPOCH),
    targets: TargetRepository = FakeTargetRepository(LocalDate.EPOCH),
    kitchen: KitchenRepository = FakeKitchenRepository(),
) = BudgetSource(foods, meals, book, budgets, targets, kitchen, clock)
