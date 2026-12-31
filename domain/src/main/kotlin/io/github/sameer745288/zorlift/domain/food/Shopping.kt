package io.github.sameer745288.zorlift.domain.food

import java.time.Instant
import java.time.LocalDate
import kotlin.math.roundToInt

/** What the user wants to cook. The amounts to buy are worked out from it each time. */
data class ShoppingChoice(
    val madeAt: Instant,
    val madeOn: LocalDate,
    val recipes: List<ChosenRecipe>,
    /** What planned meals have next to their recipes. */
    val foods: List<ChosenFood>,
    val items: List<ListedFood> = emptyList(),
) {
    /** What the plan needed when the list was made. */
    val planned: MealNeeds
        get() =
            MealNeeds(
                recipes = recipes.filter { it.plannedHalves > 0 }.associate { it.recipeId to it.plannedHalves },
                foods = foods.associate { it.variantId to it.plannedGrams },
            )
}

data class ChosenRecipe(
    val recipeId: String,
    val halfServings: Int,
    /** How much of it the plan asked for. */
    val plannedHalves: Int = 0,
)

data class ChosenFood(
    val variantId: String,
    val plannedGrams: Int,
    /** The user can leave it off the list. */
    val isWanted: Boolean = true,
)

/** What the user did with one food on the list. */
data class ListedFood(
    val foodId: String,
    /** By hand, and not because a meal needs it. */
    val isAdded: Boolean,
    /** How much was needed when it went into the bag. Null when it is not in there. */
    val tickedGrams: Int?,
)

/** Half servings of recipes and grams of the foods next to them, by their IDs. */
data class MealNeeds(
    val recipes: Map<String, Int> = emptyMap(),
    val foods: Map<String, Int> = emptyMap(),
)

fun List<PlannedMeal>.needs(): MealNeeds {
    val parts = flatMap { it.dish.parts }
    return MealNeeds(
        recipes =
            parts
                .filterIsInstance<MealPart.OfRecipe>()
                .groupBy({ it.recipe.id }, { it.halfServings })
                .mapValues { it.value.sum() },
        foods =
            parts
                .filterIsInstance<MealPart.OfFood>()
                .groupBy({ it.variant.id }, { it.grams })
                .mapValues { it.value.sum() },
    )
}

/** From today on, without what is eaten. */
fun List<PlannedMeal>.stillToEat(
    today: LocalDate,
    entries: List<FoodEntry>,
): List<PlannedMeal> = filter { it.date >= today && !it.isEaten(entries) }

/**
 * Whether the meals that this list was made for need something else now. Eating them does not count, and neither does a
 * day that is over. Both lists have to start with the day on which the list was made.
 */
fun ShoppingChoice.isOutdated(
    planned: List<PlannedMeal>,
    entries: List<FoodEntry>,
): Boolean {
    val eatenBefore = entries.filter { it.eatenAt < madeAt }.mapNotNull { it.plannedMealId }.toSet()
    return planned.filter { it.date >= madeOn && it.id !in eatenBefore }.needs() != this.planned
}

/** A week later its meals are over, and so is what the user changed about them. */
fun ShoppingChoice.isOver(today: LocalDate): Boolean = today >= madeOn.plusDays(DAYS_AHEAD.toLong())

/**
 * The list for what the plan needs now. Whoever cooked twice as much as planned still does, what was left off stays off,
 * and ticks stay. When it [startsOver], only what was added by hand and not bought comes along.
 */
fun ShoppingChoice?.madeAgain(
    needs: MealNeeds,
    now: Instant,
    today: LocalDate,
    startsOver: Boolean,
): ShoppingChoice {
    val old = this?.takeIf { !startsOver }
    val before = old?.recipes.orEmpty().associateBy { it.recipeId }
    val leftOff =
        old
            ?.foods
            .orEmpty()
            .filterNot { it.isWanted }
            .map { it.variantId }
            .toSet()
    return ShoppingChoice(
        madeAt = now,
        madeOn = today,
        recipes =
            (needs.recipes.keys + before.keys)
                .map { id ->
                    val planned = needs.recipes[id] ?: 0
                    ChosenRecipe(id, before[id]?.halvesFor(planned) ?: planned, planned)
                }.filter { it.halfServings > 0 || it.plannedHalves > 0 },
        foods = needs.foods.map { (id, grams) -> ChosenFood(id, grams, isWanted = id !in leftOff) },
        items = this?.items.orEmpty().filter { !startsOver || (it.isAdded && it.tickedGrams == null) },
    )
}

private fun ChosenRecipe.halvesFor(planned: Int): Int =
    when {
        plannedHalves == 0 -> planned + halfServings
        else -> (planned * halfServings + plannedHalves - 1) / plannedHalves
    }

/** One line of the list. */
data class ShoppingItem(
    val food: Food,
    /** The form in which it is bought. */
    val variant: FoodVariant,
    /** Null when it is on the list without a meal that needs it. */
    val grams: Int?,
    val isTicked: Boolean,
    val isAdded: Boolean,
    val isRunningLow: Boolean,
    /** What is made from it, such as 7 roti. */
    val madeInto: List<MadeFood>,
    /** Whether all of it goes into [madeInto]. */
    val isOnlyForThat: Boolean,
)

data class MadeFood(
    val food: Food,
    val variant: FoodVariant,
    val grams: Int,
)

data class ShoppingItems(
    val toBuy: List<ShoppingItem>,
    /** Needed as well, but nobody has to buy it. */
    val atHome: List<ShoppingItem>,
)

/** In the order of [foods]. A recipe that has been removed since counts no longer. */
fun Kitchen.shoppingItems(
    foods: List<Food>,
    recipes: List<Recipe>,
    today: LocalDate,
): ShoppingItems {
    val byId = foods.associateBy { it.id }
    val needed = list?.needed(foods, recipes).orEmpty().groupBy { it.buy.first.id }
    val listed = list?.items.orEmpty().associateBy { it.foodId }
    val items =
        foods.mapNotNull { food ->
            val needs = needed[food.id].orEmpty()
            val row = listed[food.id]
            val isLow = isRunningLow(food)
            val isAdded = row?.isAdded == true
            if (needs.isEmpty() && !isAdded && !isLow) return@mapNotNull null
            if (!isAdded && wasBoughtForList(food) && !hasAtHome(food, today)) return@mapNotNull null
            val grams = needs.takeIf { it.isNotEmpty() }?.sumOf { it.grams }?.toWholeGrams()
            ShoppingItem(
                food = food,
                variant = needs.firstOrNull()?.buy?.second ?: food.toBuy(food.variants.first(), byId).second,
                grams = grams,
                isTicked = row?.tickedGrams?.let { it >= (grams ?: 0) } == true,
                isAdded = isAdded,
                isRunningLow = isLow,
                madeInto =
                    needs.mapNotNull { it.made }.groupBy { it.variant.id }.values.map { same ->
                        same.first().copy(grams = same.sumOf { it.grams })
                    },
                isOnlyForThat = needs.isNotEmpty() && needs.all { it.made != null },
            )
        }
    val (atHome, toBuy) = items.partition { hasAtHome(it.food, today) && !it.isAdded }
    return ShoppingItems(toBuy, atHome)
}

/** Eaten or spoilt by now. An old list does not ask for it a second time. */
private fun Kitchen.wasBoughtForList(food: Food): Boolean =
    list != null &&
        foods.any { it.foodId == food.id && it.status == KitchenStatus.AT_HOME && it.since >= list.madeOn }

/** What the kitchen can have: everything that is bought for these recipes and planned meals. */
fun foodsToBuy(
    foods: List<Food>,
    recipes: List<Recipe>,
    planned: List<PlannedMeal>,
): Set<String> {
    val byId = foods.associateBy { it.id }
    val inRecipes = recipes.flatMap { it.ingredients }.map { it.food.toBuy(it.variant, byId) }
    val nextToThem =
        planned.flatMap { it.dish.parts }.filterIsInstance<MealPart.OfFood>().map { it.food.toBuy(it.variant, byId) }
    return (inRecipes + nextToThem).map { (food, _) -> food.id }.toSet()
}

private class Needed(
    val buy: Pair<Food, FoodVariant>,
    val grams: Double,
    /** Null when it is bought as it is. */
    val made: MadeFood?,
)

private fun ShoppingChoice.needed(
    foods: List<Food>,
    recipes: List<Recipe>,
): List<Needed> {
    val byId = foods.associateBy { it.id }
    val variants = foods.flatMap { food -> food.variants.map { it.id to (food to it) } }.toMap()
    val byRecipe = recipes.associateBy { it.id }

    fun needed(
        food: Food,
        variant: FoodVariant,
        grams: Double,
    ): Needed {
        val buy = food.toBuy(variant, byId)
        if (buy.second.id == variant.id) return Needed(buy, grams, made = null)
        val gramsToBuy = grams * variant.kcalTenths / buy.second.kcalTenths
        return Needed(buy, gramsToBuy, MadeFood(food, variant, grams.toWholeGrams()))
    }
    val inRecipes =
        this.recipes.filter { it.halfServings > 0 }.flatMap { chosen ->
            val recipe = byRecipe[chosen.recipeId] ?: return@flatMap emptyList()
            recipe.ingredients.map {
                needed(it.food, it.variant, it.grams.toDouble() * chosen.halfServings / (2 * recipe.servings))
            }
        }
    val nextToThem =
        this.foods.filter { it.isWanted }.mapNotNull { chosen ->
            variants[chosen.variantId]?.let { (food, variant) ->
                needed(food, variant, chosen.plannedGrams.toDouble())
            }
        }
    return inRecipes + nextToThem
}

/**
 * Nobody buys cooked rice or roti. What they are made from has the same energy, because cooking only adds water. Without
 * known energy it is bought as it is.
 */
private fun Food.toBuy(
    variant: FoodVariant,
    foods: Map<String, Food>,
): Pair<Food, FoodVariant> {
    val source = foods[madeFromId] ?: this
    if (source == this && variant.form != FoodForm.COOKED) return this to variant
    val raw = source.variants.firstOrNull { it.form != FoodForm.COOKED && it.kcalTenths > 0 }
    return if (raw == null || variant.kcalTenths == 0) this to variant else source to raw
}

private val FoodVariant.kcalTenths: Int get() = nutrition.kcalTenths ?: 0

private fun Double.toWholeGrams(): Int = roundToInt().coerceAtLeast(1)

fun Kitchen.tick(
    foodId: String,
    /** How much of it is needed. Null when no meal needs it. */
    grams: Int?,
    isTicked: Boolean,
): Kitchen = changeItem(foodId) { it.copy(tickedGrams = if (isTicked) grams ?: 0 else null) }

fun Kitchen.putOnList(foodId: String): Kitchen = changeItem(foodId) { it.copy(isAdded = true) }

fun Kitchen.takeOffList(foodId: String): Kitchen = changeItem(foodId) { it.copy(isAdded = false, tickedGrams = null) }

private fun Kitchen.changeItem(
    foodId: String,
    change: (ListedFood) -> ListedFood,
): Kitchen {
    if (list == null) return this
    val old = list.items.find { it.foodId == foodId } ?: ListedFood(foodId, isAdded = false, tickedGrams = null)
    val new = change(old).takeIf { it.isAdded || it.tickedGrams != null }
    return copy(list = list.copy(items = list.items.filter { it.foodId != foodId } + listOfNotNull(new)))
}

/** More servings of a recipe, or fewer with a negative number. */
fun Kitchen.addServings(
    recipeId: String,
    halfServings: Int,
): Kitchen {
    if (list == null) return this
    val old = list.recipes.find { it.recipeId == recipeId } ?: ChosenRecipe(recipeId, halfServings = 0)
    val new = old.copy(halfServings = (old.halfServings + halfServings).coerceAtLeast(0))
    val rest = list.recipes.filter { it.recipeId != recipeId }
    return copy(list = list.copy(recipes = rest + listOf(new).filter { it.halfServings > 0 || it.plannedHalves > 0 }))
}
