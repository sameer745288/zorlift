package io.github.sameer745288.zorlift.domain.food

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface FoodRepository {
    /** The own foods come first, and then the list of the app in its order. */
    val all: Flow<List<Food>>

    /** Returns the ID of the new food, or null when nothing was saved. */
    suspend fun create(food: NewFood): String?
}

interface RecipeRepository {
    /** The own recipes come first, and then the ones of the app in its order. */
    val all: Flow<List<Recipe>>

    /** Returns false when nothing was changed. */
    suspend fun changeSaved(
        id: String,
        isSaved: Boolean,
    ): Boolean

    /** Adds an own recipe, or replaces it. All of it or nothing. Returns false when nothing was saved. */
    suspend fun save(recipe: Recipe): Boolean

    /** Takes an own recipe off the list. What was logged with it stays. Returns false when nothing was changed. */
    suspend fun remove(id: String): Boolean
}

interface MealRepository {
    /** The own meals come first, and then the ones of the app in its order. */
    val all: Flow<List<SetMeal>>

    /** Adds an own meal, or replaces it. All of it or nothing. Returns false when nothing was saved. */
    suspend fun save(meal: SetMeal): Boolean

    /**
     * Takes an own meal off the list, and off the plan from [today] on. What was eaten stays.
     * Returns false when nothing was changed.
     */
    suspend fun remove(
        id: String,
        today: LocalDate,
    ): Boolean
}

interface MealPlanRepository {
    /** In the order of the days. */
    fun since(date: LocalDate): Flow<List<PlannedMeal>>

    /** Replaces what was planned, unless that is eaten. Returns false when nothing was saved. */
    suspend fun plan(
        date: LocalDate,
        meal: Meal,
        dish: Dish,
    ): Boolean

    /**
     * Fills places on the plan, and leaves those alone that have a meal by now. All of it or nothing.
     * Returns the IDs of the new plans, or null when nothing was saved.
     */
    suspend fun fill(meals: List<NewMeal>): List<String>?

    /** Leaves what is eaten. Returns false when nothing was taken off. */
    suspend fun clear(ids: List<String>): Boolean

    /** Logs the parts of a planned meal. Returns false when nothing was saved, for example because it is eaten already. */
    suspend fun eat(
        id: String,
        entries: List<FoodEntry>,
    ): Boolean
}

interface KitchenRepository {
    val kitchen: Flow<Kitchen>

    /** All of it or nothing. Returns false when nothing was saved. */
    suspend fun change(change: (Kitchen) -> Kitchen): Boolean
}

interface CookingRepository {
    /** Null when nothing is on the stove. */
    val current: Flow<Cooking?>

    /** Returns false when nothing was saved. */
    suspend fun change(cooking: Cooking?): Boolean
}

interface FoodDiaryRepository {
    /** The oldest comes first. */
    fun since(date: LocalDate): Flow<List<FoodEntry>>

    /** Adds what is new and replaces what is there. All of it or nothing. Returns false when nothing was saved. */
    suspend fun save(entries: List<FoodEntry>): Boolean

    /** Returns false when nothing was deleted. */
    suspend fun delete(ids: List<String>): Boolean
}

interface WaterRepository {
    /** The oldest comes first. */
    fun since(date: LocalDate): Flow<List<Drink>>

    /** Adds it, or replaces it when it is there. Returns false when nothing was saved. */
    suspend fun save(drink: Drink): Boolean

    /** Returns false when nothing was deleted. */
    suspend fun delete(id: String): Boolean
}

interface PriceRepository {
    /** Also the earlier ones. The oldest comes first. */
    val all: Flow<List<FoodPrice>>

    /** A price of the same food and day is replaced. All of them or nothing. Returns false when nothing was saved. */
    suspend fun save(prices: List<FoodPrice>): Boolean

    /** Also the earlier ones. What was eaten keeps its own. Returns false when there was none. */
    suspend fun remove(foodId: String): Boolean
}

interface BudgetRepository {
    /** The oldest comes first. */
    val all: Flow<List<DatedBudget>>

    /** From today on. Earlier days keep what they had. Returns false when nothing was saved. */
    suspend fun change(budget: FoodBudget): Boolean
}

interface TargetRepository {
    /** The oldest comes first. */
    val all: Flow<List<DatedTargets>>

    /** From today on. Earlier days keep what they had. Returns false when nothing was saved. */
    suspend fun change(targets: DailyTargets): Boolean
}
