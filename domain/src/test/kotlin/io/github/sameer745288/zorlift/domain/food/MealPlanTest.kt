package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MealPlanTest {
    private val today = LocalDate.of(2026, 12, 30)
    private val rajma = food("Rajma", Nutrition(3_330, 23_580, 60_010, 830))
    private val rice = food("Rice", Nutrition(3_650, 7_130, 79_950, 660))
    private val curd = food("Curd", Nutrition(610, 3_470, 4_660, 3_250), FoodPortion("katori", "katori", 155))
    private val rajmaRice =
        recipe("Rajma rice", rajma to 120, rice to 150).run {
            copy(ingredients = ingredients.map { it.copy(soaksOvernight = it.food == rajma) })
        }
    private val lunch =
        SetMeal(
            id = "rajma",
            name = "Rajma rice, curd",
            goodFor = listOf(Meal.LUNCH),
            parts = listOf(rajmaRice.part(halfServings = 2), curd.part(grams = 155)),
            isOwn = false,
        )

    @Test
    fun `a meal is the sum of its parts`() {
        assertEquals(rajmaRice.serving, SingleRecipe(rajmaRice).nutrition)
        // 473.6 kcal of the recipe and 94.6 of the curd.
        assertEquals(5_682, lunch.nutrition.kcalTenths)
        val half = lunch.copy(parts = listOf(rajmaRice.part(halfServings = 1)))
        assertEquals(2_368, half.nutrition.kcalTenths)
        val unknown = food("Chaap", Nutrition(kcalTenths = 1_000)).part(grams = 100)
        assertEquals(Nutrition(kcalTenths = 6_682), lunch.copy(parts = lunch.parts + unknown).nutrition)
    }

    @Test
    fun `one egg makes a meal one with eggs`() {
        val egg = food("Egg", Nutrition()).copy(diet = Diet.EGG).part(grams = 50)
        assertEquals(Diet.VEG, lunch.diet)
        assertEquals(Diet.EGG, lunch.copy(parts = lunch.parts + egg).diet)
    }

    @Test
    fun `only the share of one person has to soak`() {
        assertEquals(listOf(Soak(rajma, grams = 60)), lunch.soaks)
        val more = lunch.copy(parts = listOf(rajmaRice.part(halfServings = 3)))
        assertEquals(listOf(Soak(rajma, grams = 90)), more.soaks)
        assertTrue(lunch.copy(parts = listOf(curd.part(grams = 155))).soaks.isEmpty())
    }

    @Test
    fun `soya chunks count on their own and inside a recipe`() {
        val chunks = food("Soya chunks", Nutrition()).copy(id = "soya-chunks")
        assertFalse(lunch.hasSoyaChunks)
        assertTrue(SingleRecipe(recipe("Curry", chunks to 100)).hasSoyaChunks)
        assertTrue(lunch.copy(parts = listOf(chunks.part(grams = 50))).hasSoyaChunks)
    }

    @Test
    fun `a week starts today and has a place for every meal`() {
        val planned = listOf(plan(lunch, daysAhead = 1), plan(lunch, daysAhead = 7), plan(lunch, daysAhead = -1))
        val week = mealWeek(today, planned, emptyList())
        assertEquals((0L..6L).map { today.plusDays(it) }, week.map { it.date })
        assertTrue(week.all { day -> day.slots.map { it.meal } == Meal.entries })
        assertEquals(listOf(planned[0]), week.flatMap { it.slots }.mapNotNull { (it as? MealSlot.Planned)?.planned })
        assertEquals(5_682, week[1].total.nutrition.kcalTenths)
        assertEquals("Nothing planned is 0", 0, week[0].total.nutrition.kcalTenths)
    }

    @Test
    fun `what was eaten counts instead of what was planned`() {
        val plan = plan(lunch)
        val asPlanned = ate(kcal = 500, plannedMealId = plan.id)
        val tea = ate(kcal = 60, meal = Meal.SNACK)

        val before = mealDay(today, listOf(plan), listOf(tea))
        assertEquals(MealSlot.Planned(plan), before.slots[1])
        assertEquals(MealSlot.Eaten(Meal.SNACK, planned = null, listOf(tea)), before.slots[2])
        assertEquals(5_682 + 600, before.total.nutrition.kcalTenths)

        val after = mealDay(today, listOf(plan), listOf(asPlanned, tea))
        assertEquals(MealSlot.Eaten(Meal.LUNCH, plan, listOf(asPlanned)), after.slots[1])
        assertEquals(5_600, after.total.nutrition.kcalTenths)
        assertFalse(after.isFull)
    }

    @Test
    fun `something else for lunch leaves the planned one on the plan`() {
        val plan = plan(lunch)
        val samosa = ate(kcal = 300)
        val day = mealDay(today, listOf(plan), listOf(samosa))
        assertEquals(MealSlot.Planned(plan), day.slots[1])
        assertEquals(5_682 + 3_000, day.total.nutrition.kcalTenths)
    }

    @Test
    fun `a total says when a planned meal has a value missing`() {
        val chaap = lunch.copy(parts = listOf(food("Chaap", Nutrition(kcalTenths = 1_000)).part(grams = 100)))
        val total = mealDay(today, listOf(plan(chaap), plan(lunch, meal = Meal.DINNER)), emptyList()).total
        assertEquals(6_682, total.nutrition.kcalTenths)
        assertEquals(listOf(0, 1), listOf(total.withoutKcal, total.withoutProtein))
        assertNull(chaap.nutrition.proteinMilligrams)
    }

    @Test
    fun `what was eaten keeps its price, and the plan has the one of today`() {
        val foods = listOf(rajma, rice, curd)
        val paid = foods.map { FoodPrice(it.id, today, paise = 10_000, SaleUnit.WEIGHT, amount = 1_000, grams = 1_000) }
        val eaten = listOf(ate(kcal = 300).copy(paise = 2_000), ate(kcal = 60))
        val day = mealDay(today, listOf(plan(lunch, meal = Meal.DINNER)), eaten)
        assertEquals("60 g rajma, 75 g rice and 155 g curd", 2_900, PriceList(foods, paid, today).costOf(lunch))
        assertEquals(CostTotal(4_900, withoutPrice = 1), day.cost(PriceList(foods, paid, today)))
        assertEquals(CostTotal(2_000, withoutPrice = 2), day.cost(PriceList(foods, emptyList(), today)))
    }

    @Test
    fun `beans soak on the evening before, all of one kind together`() {
        val plans = listOf(plan(lunch, daysAhead = 2), plan(SingleRecipe(rajmaRice), daysAhead = 2, Meal.DINNER))
        assertNull(plans.soakOn(today))
        assertNull(plans.soakOn(today.plusDays(2)))
        val night = checkNotNull(plans.soakOn(today.plusDays(1)))
        assertEquals(plans, night.meals)
        assertEquals(listOf(Soak(rajma, grams = 120)), night.soaks)
        assertEquals(listOf(rajmaRice), night.recipes)
    }

    private fun Recipe.part(halfServings: Int) = MealPart.OfRecipe(id, this, halfServings)

    private fun Food.part(grams: Int) = MealPart.OfFood(id, this, variants.single(), grams)

    private fun plan(
        dish: Dish,
        daysAhead: Long = 0,
        meal: Meal = Meal.LUNCH,
    ) = PlannedMeal("$daysAhead $meal", today.plusDays(daysAhead), meal, dish)

    private fun ate(
        kcal: Int,
        meal: Meal = Meal.LUNCH,
        plannedMealId: String? = null,
    ) = FoodEntry(
        id = "$kcal",
        date = today,
        eatenAt = Instant.EPOCH,
        meal = meal,
        name = "Food",
        eaten = Eaten.OfFood(variantId = null, grams = 100),
        nutrition = Nutrition(kcalTenths = kcal * 10),
        plannedMealId = plannedMealId,
    )
}
