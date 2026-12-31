package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate
import kotlin.math.abs

/** What a day should have. Null is what does not matter. */
data class DayWishes(
    val kcal: Int?,
    val proteinGrams: Int?,
    /** The most that it may cost. */
    val rupees: Int?,
) {
    /** Then every day is as good as any other. */
    val hasNoAim: Boolean get() = kcal == null && proteinGrams == null

    fun isReachedWith(proteinMilligrams: Int): Boolean =
        proteinGrams == null || proteinMilligrams >= proteinGrams * ENOUGH_PER_GRAM
}

/** A meal for each time of the day. */
data class DayOfMeals(
    val meals: Map<Meal, SetMeal>,
    /** Null when the search did not look at prices. */
    val paise: Int?,
) {
    val nutrition: Nutrition get() = meals.values.map { it.nutrition }.sum()

    val proteinMilligrams: Int get() = nutrition.proteinMilligrams ?: 0

    fun with(saving: Saving): DayOfMeals = DayOfMeals(meals + (saving.meal to saving.dish), paise?.minus(saving.paise))
}

/** Another meal in place of one that costs more. */
data class Saving(
    val meal: Meal,
    val dish: SetMeal,
    val paise: Int,
    /** What the day loses. Below 0 when it gains some. */
    val proteinMilligrams: Int,
)

/** What a day has before the search fills the rest of it. */
data class DayToFill(
    val date: LocalDate,
    val empty: Set<Meal> = Meal.entries.toSet(),
    /** Of what is eaten or planned already. */
    val nutrition: Nutrition = Nutrition(0, 0),
    val paise: Int = 0,
    val hasSoya: Boolean = false,
    /** Beans for this day can no longer go into the water. */
    val isTooLateToSoak: Boolean = false,
    /** The recipes of each meal that is eaten or planned. */
    val recipes: Map<Meal, Set<String>> = emptyMap(),
    /** The IDs of the meals of the day before and the day after. */
    val near: Set<String> = emptySet(),
    /** How often each meal is there in the week. */
    val used: Map<String, Int> = emptyMap(),
)

/**
 * Tries every combination of whole meals and takes the best one. It only knows the meals that it is given, and leaves
 * out those whose energy, protein or price is unknown.
 */
class MealSearch(
    meals: List<SetMeal>,
    diet: DietFilter,
    /** Null when the price does not matter. */
    private val prices: PriceList?,
    /** The IDs of the foods that do not have to be bought. */
    atHome: Set<String> = emptySet(),
    foods: List<Food> = emptyList(),
) {
    private val groceries = Groceries(foods)
    private val options =
        meals.filter { it.diet in diet.diets }.mapNotNull { option(it, atHome) }

    private class Option(
        val meal: SetMeal,
        val paise: Int,
        val kcal: Double,
        val proteinMilligrams: Int,
        val soyaGrams: Double,
        val soaks: Boolean,
        val recipes: Set<String>,
        /** Which part of its foods is at home, from 0 to 1. */
        val atHome: Double,
    )

    private fun option(
        meal: SetMeal,
        atHome: Set<String>,
    ): Option? {
        val nutrition = meal.nutrition
        val bought = groceries.of(meal)
        return Option(
            meal = meal,
            paise = if (prices == null) 0 else prices.costOf(meal) ?: return null,
            kcal = (nutrition.kcalTenths ?: return null) / 10.0,
            proteinMilligrams = nutrition.proteinMilligrams ?: return null,
            soyaGrams = bought.filter { it.food.isSoyaChunks }.sumOf { it.grams },
            soaks = meal.soaks.isNotEmpty(),
            recipes = meal.recipeIds,
            atHome = if (bought.isEmpty()) 0.0 else bought.count { it.food.id in atHome }.toDouble() / bought.size,
        )
    }

    /** The best full day, or null when nothing fits. */
    fun bestDay(
        wishes: DayWishes,
        day: DayToFill = DayToFill(ANY_DAY),
    ): DayOfMeals? = best(day, wishes.limit) { chosen, _ -> score(wishes, day, chosen) }

    /** Leaves a meal empty when that is the only way to stay within the limit. */
    fun fill(
        wishes: DayWishes,
        day: DayToFill,
    ): Map<Meal, SetMeal> {
        val found =
            bestDay(wishes, day)
                ?: best(day, wishes.limit, canLeaveOut = true) { chosen, _ -> score(wishes, day, chosen) }
        return found?.meals.orEmpty()
    }

    /** Whatever it has in it, the full day that costs the least. */
    fun cheapestDay(): DayOfMeals? = best(DayToFill(ANY_DAY), limit = Int.MAX_VALUE) { _, paise -> paise.toDouble() }

    /**
     * The meal that can be swapped for the cheapest one, when the day still has enough protein and about the same
     * energy. Null when that saves next to nothing.
     */
    fun saving(
        day: DayOfMeals,
        wishes: DayWishes,
    ): Saving? {
        val now = day.meals.mapValues { (_, meal) -> options.first { it.meal.id == meal.id } }
        return now
            .flatMap { (meal, old) ->
                val others = now.values - old
                val otherRecipes = others.flatMap { it.recipes }.toSet()
                options
                    .filter { meal in it.meal.goodFor }
                    .filter { new -> new.soyaGrams == 0.0 || others.all { it.soyaGrams == 0.0 } }
                    .filter { new -> new.recipes.none { it in otherRecipes } && new.kcal >= old.kcal - MOST_KCAL_LOST }
                    .map { Saving(meal, it.meal, old.paise - it.paise, old.proteinMilligrams - it.proteinMilligrams) }
            }.filter { it.paise >= LEAST_SAVED_PAISE }
            .filter { wishes.isReachedWith(day.proteinMilligrams - it.proteinMilligrams) }
            .maxByOrNull { it.paise }
    }

    private val DayWishes.limit: Int get() = rupees?.takeIf { prices != null }?.let { it * PAISE } ?: Int.MAX_VALUE

    private fun best(
        day: DayToFill,
        limit: Int,
        canLeaveOut: Boolean = false,
        /** The lowest one wins. The second one is what the day costs. */
        score: (Array<Option?>, Int) -> Double,
    ): DayOfMeals? {
        val choices =
            Meal.entries.map { meal ->
                if (meal !in day.empty) return@map listOf<Option?>(null)
                val fitting = options.filter { meal in it.meal.goodFor && !(it.soaks && day.isTooLateToSoak) }
                if (canLeaveOut) fitting + null else fitting
            }
        val chosen = arrayOfNulls<Option>(Meal.entries.size)
        var best: Array<Option?>? = null
        var bestScore = Double.MAX_VALUE

        fun choose(
            index: Int,
            paise: Int,
            soyaGrams: Double,
        ) {
            if (index == chosen.size) {
                val score = score(chosen, paise)
                if (score < bestScore) {
                    bestScore = score
                    best = chosen.copyOf()
                }
                return
            }
            for (option in choices[index]) {
                val total = paise + (option?.paise ?: 0)
                val soya = soyaGrams + (option?.soyaGrams ?: 0.0)
                val isSecondSoya = soyaGrams > 0 && (option?.soyaGrams ?: 0.0) > 0
                if (total > limit || isSecondSoya || soya > MOST_SOYA_GRAMS) continue
                chosen[index] = option
                choose(index + 1, total, soya)
            }
            chosen[index] = null
        }
        // With soya in it already, a second one never fits.
        choose(0, day.paise, if (day.hasSoya) MOST_SOYA_GRAMS else 0.0)
        val found = best ?: return null
        val meals = Meal.entries.zip(found).mapNotNull { (meal, option) -> option?.let { meal to it } }
        return DayOfMeals(
            meals = meals.associate { (meal, option) -> meal to option.meal },
            paise = if (prices == null) null else day.paise + meals.sumOf { (_, option) -> option.paise },
        )
    }

    private fun score(
        wishes: DayWishes,
        day: DayToFill,
        chosen: Array<Option?>,
    ): Double {
        var kcal = (day.nutrition.kcalTenths ?: 0) / 10.0
        var protein = day.nutrition.proteinMilligrams ?: 0
        var score = 0.0
        var atHome = 0.0
        chosen.forEachIndexed { index, option ->
            val meal = Meal.entries[index]
            if (option == null) {
                if (meal in day.empty) score += LEFT_OUT
                return@forEachIndexed
            }
            kcal += option.kcal
            protein += option.proteinMilligrams
            atHome += option.atHome
            // People eat the same snack more often than the same dinner.
            if (option.meal.id in day.near) score += if (meal == Meal.SNACK) 3 else 22
            score += (day.used[option.meal.id] ?: 0) * if (meal == Meal.SNACK) 1 else 7
        }
        wishes.kcal?.let { score += abs(kcal - it) / 20 }
        wishes.proteinGrams?.let { score += (it - protein / 1_000.0).coerceAtLeast(0.0) * 1.5 }
        val lunch = chosen[Meal.LUNCH.ordinal]?.recipes ?: day.recipes[Meal.LUNCH].orEmpty()
        val dinner = chosen[Meal.DINNER.ordinal]?.recipes ?: day.recipes[Meal.DINNER].orEmpty()
        if (lunch.any { it in dinner }) score += SAME_DISH
        // Only decides between days that are about as good.
        return score - atHome
    }

    private companion object {
        const val MOST_SOYA_GRAMS = 50.5
        const val LEFT_OUT = 10_000
        const val SAME_DISH = 30
        const val LEAST_SAVED_PAISE = 10 * PAISE
        const val MOST_KCAL_LOST = 150
    }
}

private val Dish.recipeIds: Set<String>
    get() = parts.filterIsInstance<MealPart.OfRecipe>().map { it.recipe.id }.toSet()

/** A meal that the search put into a gap. */
data class NewMeal(
    val date: LocalDate,
    val meal: Meal,
    val dish: SetMeal,
)

/**
 * Meals for the gaps of these days, one day after the other. What is eaten or planned stays. The meals of today that
 * are over are no gaps.
 */
fun MealSearch.fillWeek(
    days: List<MealDay>,
    now: Meal,
    prices: PriceList?,
    /** Goes into the first day with nothing on it, because the user has seen and liked it. */
    first: DayOfMeals? = null,
    wishes: (LocalDate) -> DayWishes,
): List<NewMeal> {
    val found = mutableListOf<NewMeal>()
    var wanted = first
    val dishes = days.associate { it.date to it.dishIds.toMutableList() }
    days.forEachIndexed { index, day ->
        val gaps = day.gaps(isToday = index == 0, now)
        if (gaps.isEmpty()) return@forEachIndexed
        val near = listOf(-1L, 1L).flatMap { dishes[day.date.plusDays(it)].orEmpty() }.toSet()
        val used =
            dishes.values
                .flatten()
                .groupingBy { it }
                .eachCount()
        val canBeFirst = gaps.size == Meal.entries.size && !(index == 0 && wanted?.soaks == true)
        val meals =
            wanted?.meals?.takeIf { canBeFirst }?.also { wanted = null }
                ?: fill(wishes(day.date), day.toFill(gaps, prices, isToday = index == 0).copy(near = near, used = used))
        meals.forEach { (meal, dish) ->
            found += NewMeal(day.date, meal, dish)
            dishes.getValue(day.date) += dish.id
        }
    }
    return found
}

private val DayOfMeals.soaks: Boolean get() = meals.values.any { it.soaks.isNotEmpty() }

/** What the search can fill. Of today only what is still to come. */
fun MealDay.gaps(
    isToday: Boolean,
    now: Meal,
): Set<Meal> =
    slots
        .filterIsInstance<MealSlot.Empty>()
        .map { it.meal }
        .filter { !isToday || it >= now }
        .toSet()

private val MealDay.dishIds: List<String>
    get() =
        slots.mapNotNull { slot ->
            when (slot) {
                is MealSlot.Empty -> null
                is MealSlot.Planned -> (slot.planned.dish as? SetMeal)?.id
                is MealSlot.Eaten -> (slot.planned?.dish as? SetMeal)?.id
            }
        }

private fun MealDay.toFill(
    gaps: Set<Meal>,
    prices: PriceList?,
    isToday: Boolean,
): DayToFill {
    val planned = slots.filterIsInstance<MealSlot.Planned>().map { it.planned }
    val recipes =
        planned.associate { it.meal to it.dish.recipeIds } +
            eaten.groupBy { it.meal }.mapValues { (_, entries) ->
                entries.mapNotNull { (it.eaten as? Eaten.OfRecipe)?.recipeId }.toSet()
            }
    return DayToFill(
        date = date,
        empty = gaps,
        nutrition = total.nutrition,
        paise = if (prices == null) 0 else cost(prices).paise,
        hasSoya = planned.any { it.dish.hasSoyaChunks } || eatenDishes.any { it.hasSoyaChunks },
        isTooLateToSoak = isToday,
        recipes = recipes,
    )
}

private val MealDay.eatenDishes: List<Dish>
    get() = slots.filterIsInstance<MealSlot.Eaten>().mapNotNull { it.planned?.dish }

/** For a day that is not in the plan yet. */
private val ANY_DAY = LocalDate.ofEpochDay(0)

/** 95% of the protein counts as reached, in milligrams for each gram of it. */
private const val ENOUGH_PER_GRAM = 950
internal const val PAISE = 100
