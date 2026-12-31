package io.github.sameer745288.zorlift.domain.food

import java.time.LocalDate

data class PlannedMeal(
    val id: String,
    val date: LocalDate,
    val meal: Meal,
    val dish: Dish,
)

/** What a day looks like on the plan. */
data class MealDay(
    val date: LocalDate,
    /** One for each [Meal], in order. */
    val slots: List<MealSlot>,
    /** Everything that was eaten, and what is still planned. */
    val total: FoodTotal,
    val eaten: List<FoodEntry> = emptyList(),
) {
    val isFull: Boolean get() = slots.none { it is MealSlot.Empty }

    /** What was eaten keeps the price of its day. */
    fun cost(prices: PriceList): CostTotal =
        (eaten.map { it.paise } + stillPlanned.map { prices.costOf(it.dish) }).totalCost()

    val stillPlanned: List<PlannedMeal> get() = slots.filterIsInstance<MealSlot.Planned>().map { it.planned }
}

sealed interface MealSlot {
    val meal: Meal

    data class Empty(
        override val meal: Meal,
    ) : MealSlot

    data class Planned(
        val planned: PlannedMeal,
    ) : MealSlot {
        override val meal: Meal get() = planned.meal
    }

    /** What was eaten counts, and no longer what was planned. */
    data class Eaten(
        override val meal: Meal,
        /** Null when it was not planned. */
        val planned: PlannedMeal?,
        val entries: List<FoodEntry>,
    ) : MealSlot
}

/** The days from [today] on. Both lists may hold other days too. */
fun mealWeek(
    today: LocalDate,
    planned: List<PlannedMeal>,
    entries: List<FoodEntry>,
): List<MealDay> = List(DAYS_AHEAD) { mealDay(today.plusDays(it.toLong()), planned, entries) }

fun mealDay(
    date: LocalDate,
    planned: List<PlannedMeal>,
    entries: List<FoodEntry>,
): MealDay {
    val eaten = entries.filter { it.date == date }
    val slots =
        Meal.entries.map { meal ->
            val plan = planned.find { it.date == date && it.meal == meal }
            val eatenThen = eaten.filter { it.meal == meal }
            when {
                plan != null && !plan.isEaten(eaten) -> MealSlot.Planned(plan)
                eatenThen.isNotEmpty() -> MealSlot.Eaten(meal, plan, eatenThen)
                else -> MealSlot.Empty(meal)
            }
        }
    val stillPlanned = slots.filterIsInstance<MealSlot.Planned>().map { it.planned.dish.nutrition }
    return MealDay(date, slots, (eaten.map { it.nutrition } + stillPlanned).total(), eaten)
}

/** Once a part of it is logged. Without any part left it is only planned again. */
fun PlannedMeal.isEaten(entries: List<FoodEntry>): Boolean = entries.any { it.plannedMealId == id }

/** Beans that go into the water in the evening, for the meals of the day after. */
data class SoakNight(
    val night: LocalDate,
    val meals: List<PlannedMeal>,
) {
    /** Each kind once. */
    val soaks: List<Soak>
        get() =
            meals
                .flatMap { it.dish.soaks }
                .groupBy { it.food.id }
                .values
                .map { same -> Soak(same.first().food, same.sumOf { it.grams }) }

    /** What is cooked with them. Each recipe once. */
    val recipes: List<Recipe>
        get() =
            meals
                .flatMap { it.dish.parts }
                .filterIsInstance<MealPart.OfRecipe>()
                .map { it.recipe }
                .filter { recipe -> recipe.ingredients.any { it.soaksOvernight } }
                .distinctBy { it.id }
}

/** What has to soak on the evening of [night]. Null when there is nothing. */
fun List<PlannedMeal>.soakOn(night: LocalDate): SoakNight? =
    filter { it.date == night.plusDays(1) && it.dish.soaks.isNotEmpty() }
        .takeIf { it.isNotEmpty() }
        ?.let { SoakNight(night, it) }

const val DAYS_AHEAD = 7
