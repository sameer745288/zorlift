package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate
import kotlin.math.roundToInt

/** What the user paid for a food, and for how much of it. A new price is a new one, so the old one is still known. */
data class FoodPrice(
    val foodId: String,
    val since: LocalDate,
    val paise: Int,
    val unit: SaleUnit,
    /** Grams, millilitres or portions, as the user typed it. */
    val amount: Int,
    /** What that weighs. */
    val grams: Int,
) {
    /** For a kilo, a litre or one portion. */
    val paisePerUnit: Int
        get() = (paise.toDouble() * (if (unit == SaleUnit.PORTION) 1 else THOUSAND) / amount).roundToInt()

    companion object {
        /** A lakh of rupees, so that a typing mistake can not overflow a sum. */
        const val MOST_PAISE = 10_000_000
        const val MOST_AMOUNT = 100_000
        private const val THOUSAND = 1_000
    }
}

val Food.saleUnit: SaleUnit get() = soldBy?.unit ?: SaleUnit.WEIGHT

/** What [amount] of a food weighs, in the unit in which it is sold. */
fun Food.gramsOf(amount: Int): Int =
    when (soldBy?.unit) {
        null, SaleUnit.WEIGHT -> amount
        SaleUnit.LITRE -> (amount.toLong() * soldBy.grams / 1_000).toInt().coerceAtLeast(1)
        SaleUnit.PORTION -> amount * soldBy.grams
    }

/**
 * What things cost on one day, in paise. Null is unknown, and never the same as 0: a dish with one ingredient without a
 * price has none itself.
 */
class PriceList(
    private val foods: List<Food>,
    private val prices: List<FoodPrice>,
    private val date: LocalDate,
) {
    private val groceries = Groceries(foods)
    private val byFood =
        prices
            .filter { it.since <= date }
            .groupBy { it.foodId }
            .mapValues { (_, same) -> same.maxBy { it.since } }

    /** The user has not entered any. */
    val isEmpty: Boolean get() = byFood.isEmpty()

    fun priceOf(foodId: String): FoodPrice? = byFood[foodId]

    /** As it will be once this one is saved. */
    fun with(price: FoodPrice): PriceList =
        PriceList(foods, prices.filterNot { it.foodId == price.foodId && it.since == price.since } + price, date)

    fun costOf(grocery: Grocery): Int? = exactCostOf(grocery)?.roundToInt()

    fun costOf(
        food: Food,
        variant: FoodVariant,
        grams: Int,
    ): Int? = costOf(groceries.of(food, variant, grams.toDouble()))

    fun costOf(part: MealPart): Int? = costOf(groceries.of(part))

    fun costOf(dish: Dish): Int? = costOf(groceries.of(dish))

    /** One serving of it. */
    fun costOf(recipe: Recipe): Int? = costOf(SingleRecipe(recipe))

    /** Null as well when the food or the recipe is gone. */
    fun costOf(
        eaten: Eaten,
        recipes: List<Recipe>,
    ): Int? =
        when (eaten) {
            is Eaten.OfFood -> {
                val food = foods.find { food -> food.variants.any { it.id == eaten.variantId } }
                food?.let { costOf(it, it.variants.first { variant -> variant.id == eaten.variantId }, eaten.grams) }
            }

            is Eaten.OfRecipe -> {
                recipes.find { it.id == eaten.recipeId }?.let { costOf(MealPart.OfRecipe("", it, eaten.halfServings)) }
            }
        }

    /** The food with the most protein for the money, among those with a price. */
    fun cheapestProtein(): Food? =
        foods
            .mapNotNull { food -> food.paiseForProtein()?.let { food to it } }
            .minByOrNull { (_, paise) -> paise }
            ?.first

    private fun Food.paiseForProtein(): Double? {
        val price = byFood[id] ?: return null
        val asSold = variants.firstOrNull { it.form != FoodForm.COOKED } ?: return null
        val protein = asSold.nutrition.proteinMilligrams?.takeIf { it > 0 } ?: return null
        return price.paise.toDouble() / price.grams / protein
    }

    /** What is bought for it and has no price yet. Each food once. */
    fun withoutPrice(dish: Dish): List<Food> =
        groceries
            .of(dish)
            .map { it.food }
            .filter { it.id !in byFood }
            .distinctBy { it.id }

    private fun costOf(groceries: List<Grocery>): Int? {
        if (groceries.isEmpty()) return null
        return groceries.sumOf { exactCostOf(it) ?: return null }.roundToInt()
    }

    private fun exactCostOf(grocery: Grocery): Double? =
        byFood[grocery.food.id]?.let { grocery.grams * it.paise / it.grams }
}

/** A sum of money that knows how many things it had to leave out. */
data class CostTotal(
    val paise: Int,
    val withoutPrice: Int,
) {
    /** Then the sum says nothing. */
    val isUnknown: Boolean get() = paise == 0 && withoutPrice > 0
}

fun Collection<Int?>.totalCost(): CostTotal = CostTotal(filterNotNull().sum(), count { it == null })
