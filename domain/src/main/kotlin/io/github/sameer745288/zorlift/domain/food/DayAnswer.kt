package io.github.sameer745288.zorlift.domain.food

import java.util.BitSet

/** What the search says about one day within a budget. */
sealed interface DayAnswer {
    /** With enough protein, as far as the user has a target for it. */
    data class Enough(
        val day: DayOfMeals,
        val saving: Saving?,
    ) : DayAnswer

    /** The best day there is, but short of protein. */
    data class TooLittleProtein(
        val day: DayOfMeals,
        val ways: List<Way>,
    ) : DayAnswer {
        val wouldMoneyHelp: Boolean get() = ways.any { it is Way.Spend }
    }

    /** Four meals cost more than that. */
    data class NothingFits(
        val cheapest: DayOfMeals,
        val ways: List<Way>,
    ) : DayAnswer

    /** No prices, or no meal for a time of the day. */
    data object NoFullDay : DayAnswer
}

/** Something that helps. The search has tried each one that promises a day. */
sealed interface Way {
    data class Spend(
        val rupeesADay: Int,
        val day: DayOfMeals,
    ) : Way

    data class EatMoreKinds(
        val diet: DietFilter,
        val day: DayOfMeals,
    ) : Way

    data class AimLower(
        val proteinGrams: Int,
    ) : Way

    data object OwnMeal : Way
}

fun answerFor(
    wishes: DayWishes,
    diet: DietFilter,
    search: (DietFilter) -> MealSearch,
): DayAnswer {
    val own = search(diet)
    val day = own.bestDay(wishes)
    if (day == null) {
        val cheapest = own.cheapestDay() ?: return DayAnswer.NoFullDay
        val rupees = cheapest.paise?.let(::toDayLimit) ?: return DayAnswer.NoFullDay
        val spend = own.bestDay(wishes.copy(rupees = rupees))?.let { Way.Spend(rupees, it) }
        val others = diet.wider.firstNotNullOfOrNull { wider -> search(wider).bestDay(wishes)?.let { wider to it } }
        val eatMore = others?.let { (wider, found) -> Way.EatMoreKinds(wider, found) }
        return DayAnswer.NothingFits(cheapest, listOfNotNull(spend, eatMore, Way.OwnMeal))
    }
    if (wishes.isReachedWith(day.proteinMilligrams)) return DayAnswer.Enough(day, own.saving(day, wishes))
    val eatMore =
        diet.wider.firstNotNullOfOrNull { wider ->
            search(wider).dayThatReaches(wishes)?.let { Way.EatMoreKinds(wider, it) }
        }
    val ways = listOfNotNull(own.spendingMore(wishes), eatMore, Way.OwnMeal, day.aimingLower(wishes))
    return DayAnswer.TooLittleProtein(day, ways)
}

private fun MealSearch.dayThatReaches(wishes: DayWishes): DayOfMeals? =
    bestDay(wishes)?.takeIf { wishes.isReachedWith(it.proteinMilligrams) }

/** The first step up that has a day with enough protein. */
private fun MealSearch.spendingMore(wishes: DayWishes): Way.Spend? {
    val limit = wishes.rupees ?: return null
    // Without any limit the search takes this one, so more money than it costs never helps.
    val most = dayThatReaches(wishes.copy(rupees = null))?.paise?.let(::toDayLimit) ?: return null
    return (toDayLimit((limit + 1) * PAISE)..most step RUPEES_STEP).firstNotNullOfOrNull { rupees ->
        dayThatReaches(wishes.copy(rupees = rupees))?.let { Way.Spend(rupees, it) }
    }
}

/** Only when that is not much less than the user wants. */
private fun DayOfMeals.aimingLower(wishes: DayWishes): Way.AimLower? {
    val lower = proteinMilligrams / 1_000 / DailyTargets.GRAMS_STEP * DailyTargets.GRAMS_STEP
    return Way.AimLower(lower).takeIf { lower * 5 >= (wishes.proteinGrams ?: 0) * 4 }
}

/** The next ten rupees up, because the budget goes in steps of that. */
private fun toDayLimit(paise: Int): Int = (paise + RUPEES_STEP * PAISE - 1) / (RUPEES_STEP * PAISE) * RUPEES_STEP

private val DietFilter.wider: List<DietFilter>
    get() =
        when (this) {
            DietFilter.VEGETARIAN -> listOf(DietFilter.WITH_EGGS, DietFilter.EVERYTHING)
            DietFilter.WITH_EGGS -> listOf(DietFilter.EVERYTHING)
            DietFilter.EVERYTHING -> emptyList()
        }

/** What the user has to enter before the search can work with prices. */
data class PricesToEnter(
    /** Everything that their meals are made of. */
    val foods: List<Food>,
    /** Those of [foods] without a price. The ones that complete a day soonest come first. */
    val missing: List<Food>,
    /** How many of the first ones a full day takes. 0 when there is one, null when no price would help. */
    val missingForADay: Int?,
    /** The meals that the search leaves out until then. */
    val mealsLeftOut: Int,
)

fun pricesToEnter(
    meals: List<SetMeal>,
    diet: DietFilter,
    foods: List<Food>,
    prices: PriceList,
): PricesToEnter {
    val groceries = Groceries(foods)
    val fitting = meals.filter { it.diet in diet.diets }
    val uses = fitting.flatMap { meal -> groceries.of(meal).map { it.food }.distinctBy { it.id } }
    val count = uses.groupingBy { it.id }.eachCount()
    val all = uses.distinctBy { it.id }.sortedByDescending { count.getValue(it.id) }
    val missing = all.filter { prices.priceOf(it.id) == null }
    val index = missing.withIndex().associate { (index, food) -> food.id to index }
    val needs = fitting.associateWith { meal -> prices.withoutPrice(meal).mapNotNull { index[it.id] }.toBitSet() }
    val first = fewestForADay(needs)
    return PricesToEnter(
        foods = all,
        missing = missing.withIndex().sortedByDescending { first?.get(it.index) == true }.map { it.value },
        missingForADay = first?.cardinality(),
        mealsLeftOut = needs.count { !it.value.isEmpty },
    )
}

/** The missing prices of the day that has the fewest of them. */
private fun fewestForADay(needs: Map<SetMeal, BitSet>): BitSet? {
    var fewest: BitSet? = null

    fun choose(
        index: Int,
        missing: BitSet,
        hasSoya: Boolean,
    ) {
        if (missing.cardinality() >= (fewest?.cardinality() ?: Int.MAX_VALUE)) return
        val time = Meal.entries.getOrNull(index)
        if (time == null) {
            fewest = missing
            return
        }
        needs.forEach { (meal, own) ->
            if (time !in meal.goodFor || (hasSoya && meal.hasSoyaChunks)) return@forEach
            val both = (missing.clone() as BitSet).apply { or(own) }
            choose(index + 1, both, hasSoya || meal.hasSoyaChunks)
        }
    }
    choose(0, BitSet(), hasSoya = false)
    return fewest
}

private const val RUPEES_STEP = FoodBudget.STEP / FoodBudget.DAYS_A_MONTH

private fun List<Int>.toBitSet() = BitSet().also { bits -> forEach(bits::set) }
