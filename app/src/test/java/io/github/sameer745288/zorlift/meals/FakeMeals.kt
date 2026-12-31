package io.github.sameer745288.zorlift.meals

import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.Dish
import io.github.sameer745288.zorlift.domain.food.Food
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodForm
import io.github.sameer745288.zorlift.domain.food.FoodVariant
import io.github.sameer745288.zorlift.domain.food.Ingredient
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.MealPlanRepository
import io.github.sameer745288.zorlift.domain.food.MealRepository
import io.github.sameer745288.zorlift.domain.food.NewMeal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.isEaten
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.recipe.PlainRice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** 240 kcal and 6.4 g protein. */
internal val TwoRoti =
    SetMeal(
        id = "2-roti",
        name = "2 roti",
        goodFor = listOf(Meal.BREAKFAST, Meal.DINNER),
        parts = listOf(MealPart.OfFood("2-roti-1", Roti, Roti.variants.single(), grams = 80)),
        isOwn = false,
    )

/** 130 kcal and 2.7 g protein next to the 547.5 kcal and 10.7 g protein of the recipe. */
internal val RiceTwice =
    SetMeal(
        id = "rice-twice",
        name = "Rice twice",
        goodFor = listOf(Meal.LUNCH, Meal.DINNER),
        parts =
            listOf(
                MealPart.OfRecipe("rice-twice-1", PlainRice, halfServings = 2),
                MealPart.OfFood("rice-twice-2", Rice, Rice.variants.last(), grams = 100),
            ),
        isOwn = false,
    )

internal val SoyaPart =
    MealPart.OfFood("soya-1", Roti.copy(id = "soya-chunks"), Roti.variants.single(), grams = 50)

internal val Rajma =
    Food(
        id = "rajma",
        name = "Rajma",
        otherNames = emptyList(),
        detail = null,
        diet = Diet.VEG,
        variants = listOf(FoodVariant("rajma-raw", FoodForm.RAW, Nutrition(3_330, 23_580), emptyList())),
        isOwn = false,
    )

/** One serving, with 60 g of beans that soak overnight. */
internal val RajmaMeal =
    SetMeal(
        id = "rajma-meal",
        name = "Rajma",
        goodFor = listOf(Meal.LUNCH, Meal.DINNER),
        parts =
            listOf(
                MealPart.OfRecipe(
                    id = "rajma-meal-1",
                    recipe =
                        PlainRice.copy(
                            id = "rajma-curry",
                            name = "Rajma curry",
                            ingredients =
                                listOf(
                                    Ingredient(
                                        id = "rajma",
                                        food = Rajma,
                                        variant = Rajma.variants.single(),
                                        grams = 120,
                                        soaksOvernight = true,
                                    ),
                                ),
                            steps = emptyList(),
                        ),
                    halfServings = 2,
                ),
            ),
        isOwn = false,
    )

class FakeMealRepository(
    vararg meals: SetMeal,
) : MealRepository {
    var canSave = true

    override val all = MutableStateFlow(meals.toList())

    override suspend fun save(meal: SetMeal): Boolean {
        if (canSave) all.value = listOf(meal) + all.value.filter { it.id != meal.id }
        return canSave
    }

    override suspend fun remove(
        id: String,
        today: LocalDate,
    ): Boolean {
        if (canSave) all.value = all.value.filter { it.id != id }
        return canSave
    }
}

class FakeMealPlanRepository(
    private val diary: FakeFoodDiaryRepository,
    vararg planned: PlannedMeal,
) : MealPlanRepository {
    var canSave = true

    val planned = MutableStateFlow(planned.toList())

    override fun since(date: LocalDate): Flow<List<PlannedMeal>> =
        planned.map { all -> all.filter { it.date >= date }.sortedWith(compareBy({ it.date }, { it.meal })) }

    override suspend fun plan(
        date: LocalDate,
        meal: Meal,
        dish: Dish,
    ): Boolean {
        val old = planned.value.find { it.date == date && it.meal == meal }
        if (!canSave || old?.isEaten(diary.entries.value) == true) return false
        planned.value = planned.value - setOfNotNull(old) + plannedMeal(date, meal, dish)
        return true
    }

    override suspend fun fill(meals: List<NewMeal>): List<String>? {
        if (!canSave) return null
        val taken = planned.value.map { it.date to it.meal }
        val new = meals.filter { (it.date to it.meal) !in taken }.map { plannedMeal(it.date, it.meal, it.dish) }
        planned.value += new
        return new.map { it.id }
    }

    override suspend fun clear(ids: List<String>): Boolean {
        val old = planned.value.filter { it.id in ids && !it.isEaten(diary.entries.value) }
        if (!canSave || old.isEmpty()) return false
        planned.value -= old.toSet()
        return true
    }

    override suspend fun eat(
        id: String,
        entries: List<FoodEntry>,
    ): Boolean {
        val old = planned.value.find { it.id == id }
        if (!canSave || old == null || old.isEaten(diary.entries.value)) return false
        return diary.save(entries.map { it.copy(plannedMealId = id) })
    }
}

internal fun plannedMeal(
    date: LocalDate,
    meal: Meal,
    dish: Dish,
) = PlannedMeal("$date $meal ${dish.name}", date, meal, dish)
