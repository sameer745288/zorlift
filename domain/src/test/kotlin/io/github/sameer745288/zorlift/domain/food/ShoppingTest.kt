package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class ShoppingTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val now = Instant.parse("2026-12-31T08:00:00Z")
    private val onion = food("Onion", Nutrition(400)).copy(shopSection = ShopSection.VEGETABLES_AND_FRUIT)
    private val oil = food("Oil", Nutrition(8_840)).copy(shopSection = ShopSection.DRY_GOODS)
    private val atta = food("Atta", Nutrition(3_400)).copy(shopSection = ShopSection.DRY_GOODS)
    private val roti = food("Roti", Nutrition(2_990)).copy(madeFromId = atta.id)
    private val curd = food("Curd", Nutrition(610)).copy(shopSection = ShopSection.DAIRY_EGGS_AND_MEAT)
    private val rice =
        food("Rice", Nutrition(3_650)).run {
            val raw = variants.single().copy(form = FoodForm.RAW)
            copy(variants = listOf(raw, raw.copy("rice-cooked", FoodForm.COOKED, Nutrition(1_300))))
        }
    private val library = listOf(onion, curd, oil, atta, roti, rice)
    private val curry = recipe("Curry", onion to 100, oil to 15)
    private val salad = recipe("Salad", onion to 60)
    private val recipes = listOf(curry, salad)

    @Test
    fun `the same ingredient is added up over the recipes`() {
        val items = kitchen(curry to 4, salad to 2).toBuy()
        assertEquals(listOf("Onion" to 130, "Oil" to 15), items.map { it.food.name to it.grams })
        assertEquals("One and a half servings", 75, kitchen(curry to 3).toBuy().first().grams)
        assertTrue("Removed since", kitchen(curry to 4).shoppingItems(library, listOf(salad), today).toBuy.isEmpty())
    }

    @Test
    fun `roti is bought as flour and cooked rice as raw rice`() {
        val items = kitchen(foods = listOf(ChosenFood(roti.variants.single().id, 280), ChosenFood("rice-cooked", 200)))
        val (flour, raw) = items.toBuy()
        assertEquals("Atta" to 246, flour.food.name to flour.grams)
        assertEquals(listOf("Roti" to 280), flour.madeInto.map { it.food.name to it.grams })
        assertTrue(flour.isOnlyForThat)
        assertEquals(FoodForm.RAW to 71, raw.variant.form to raw.grams)
    }

    @Test
    fun `flour for something else is not only for the roti`() {
        val paratha = recipe("Paratha", atta to 100)
        val kitchen = kitchen(paratha to 2, foods = listOf(ChosenFood(roti.variants.single().id, 40)))
        val flour = kitchen.shoppingItems(library, listOf(paratha), today).toBuy.single()
        assertEquals(85, flour.grams)
        assertFalse(flour.isOnlyForThat)
        val unknown = library.map { if (it == atta) it.copy(variants = food("Atta", Nutrition()).variants) else it }
        val asItIs = kitchen(foods = listOf(ChosenFood(roti.variants.single().id, 40)))
        assertEquals(
            "Nobody knows how much flour",
            "Roti" to 40,
            asItIs
                .shoppingItems(unknown, recipes, today)
                .toBuy
                .single()
                .let { it.food.name to it.grams },
        )
    }

    @Test
    fun `what is at home is not bought, and running low brings it back`() {
        val kitchen = kitchen(curry to 2).putAway(setOf(oil.id), today.minusDays(90))
        assertEquals(listOf("Oil"), kitchen.shoppingItems(library, recipes, today).atHome.map { it.food.name })
        assertEquals(listOf("Onion"), kitchen.toBuy().map { it.food.name })

        val low = kitchen.runLow(oil.id, today)
        assertEquals(listOf("Onion", "Oil"), low.toBuy().map { it.food.name })
        val alone = Kitchen().runLow(oil.id, today).toBuy().single()
        assertNull("No meal needs it", alone.grams)
        assertTrue(alone.isRunningLow)
        assertEquals("Wanted by hand", listOf("Onion", "Oil"), kitchen.putOnList(oil.id).toBuy().map { it.food.name })
    }

    @Test
    fun `fresh food leaves the kitchen after a week`() {
        val bought = Kitchen().putAway(setOf(onion.id, oil.id), today.minusDays(1))
        val kitchen = bought.copy(list = kitchen(curry to 2).list)
        assertTrue(kitchen.toBuy(today.plusDays(5)).isEmpty())
        assertEquals(listOf("Onion"), kitchen.toBuy(today.plusDays(6)).map { it.food.name })
    }

    @Test
    fun `an old list does not ask again for what was bought for it`() {
        val kitchen = kitchen(curry to 2).putAway(setOf(onion.id, oil.id), today)
        assertTrue(kitchen.toBuy(today.plusDays(20)).isEmpty())
        assertEquals(
            "Nor does it say that it is still there",
            listOf("Oil"),
            kitchen.shoppingItems(library, recipes, today.plusDays(20)).atHome.map { it.food.name },
        )
        val next = kitchen.copy(list = kitchen.list?.copy(madeOn = today.plusDays(7)))
        assertEquals("A new list does", listOf("Onion"), next.toBuy(today.plusDays(7)).map { it.food.name })
        val low = kitchen.runLow(onion.id, today.plusDays(2))
        assertEquals(listOf("Onion"), low.toBuy(today.plusDays(20)).map { it.food.name })
    }

    @Test
    fun `a tick goes when more is needed now`() {
        val ticked = kitchen(curry to 2).tick(onion.id, grams = 50, isTicked = true)
        assertEquals(listOf(true, false), ticked.toBuy().map { it.isTicked })
        assertTrue(
            "Less",
            ticked
                .addServings(curry.id, -1)
                .toBuy()
                .first()
                .isTicked,
        )
        assertFalse(
            "More",
            ticked
                .addServings(salad.id, 2)
                .toBuy()
                .first()
                .isTicked,
        )
        assertEquals(kitchen(curry to 2), ticked.tick(onion.id, grams = 50, isTicked = false))
    }

    @Test
    fun `what is put away leaves the list, and can come back`() {
        val before = kitchen(curry to 2).putOnList(curd.id).tick(curd.id, null, true).tick(onion.id, 50, true)
        assertEquals(listOf(true, true, false), before.toBuy().map { it.isTicked })
        val after = before.putAway(setOf(curd.id, onion.id), today)
        assertEquals(listOf("Oil"), after.toBuy().map { it.food.name })
        val undone = after.tick(oil.id, 8, true).restore(before, setOf(curd.id, onion.id))
        assertEquals("The oil was ticked since", listOf(true, true, true), undone.toBuy().map { it.isTicked })
        assertTrue(undone.foods.isEmpty())
        assertEquals(listOf("Onion", "Oil"), before.takeOffList(curd.id).toBuy().map { it.food.name })
    }

    @Test
    fun `what is at home leaves the list, and comes back without its tick`() {
        val kitchen = kitchen(curry to 2).putOnList(curd.id).tick(oil.id, 8, true)
        val atHome = kitchen.putAway(setOf(curd.id), today).putAway(setOf(oil.id), today)
        assertEquals(listOf("Onion"), atHome.toBuy().map { it.food.name })
        val low = kitchen.runLow(oil.id, today).useUp(curd.id, today)
        assertEquals(listOf("Onion", "Curd", "Oil"), low.toBuy().map { it.food.name })
        assertTrue(low.toBuy().none { it.isTicked })
        assertEquals(
            "Only what is needed",
            listOf(
                "Onion",
                "Oil",
            ),
            atHome.useUp(curd.id, today).useUp(oil.id, today).toBuy().map {
                it.food.name
            },
        )
    }

    @Test
    fun `a list is made from what is planned and not eaten`() {
        val dal = plan("dal", part(curry, 2), part(roti, 80))
        val lunch = plan("lunch", part(curry, 1), part(roti, 40), daysAhead = 2)
        val eaten = plan("eaten", part(salad, 2))
        val old = plan("old", part(salad, 2), daysAhead = -1)
        val needs = listOf(dal, lunch, eaten, old).stillToEat(today, listOf(ate(eaten))).needs()
        assertEquals(mapOf(curry.id to 3), needs.recipes)
        assertEquals(mapOf(roti.variants.single().id to 120), needs.foods)
    }

    @Test
    fun `only other meals make a list outdated`() {
        val breakfast = plan("breakfast", part(salad, 2))
        val dal = plan("dal", part(curry, 2))
        val lunch = plan("lunch", part(curry, 2), daysAhead = 1)
        val before = listOf(ate(breakfast, now.minusSeconds(60)))
        val plans = listOf(breakfast, dal, lunch)
        val list = null.madeAgain(plans.stillToEat(today, before).needs(), now, today, startsOver = false)
        assertFalse(list.isOutdated(plans, before))
        assertFalse("Eaten since", list.isOutdated(plans, before + ate(dal, now.plusSeconds(60))))
        assertFalse(
            "On another day",
            list.isOutdated(listOf(breakfast, lunch, dal.copy(date = today.plusDays(3))), before),
        )
        assertTrue("Taken off", list.isOutdated(listOf(breakfast, dal), before))
        assertTrue("One more", list.isOutdated(plans + plan("more", part(salad, 2), daysAhead = 2), before))
        assertTrue("Not eaten after all", list.isOutdated(plans, emptyList()))
    }

    @Test
    fun `an update keeps what the user changed about the old list`() {
        val old =
            choice(
                recipes = listOf(ChosenRecipe("dal", 8, plannedHalves = 4), ChosenRecipe("own", 2)),
                foods = listOf(ChosenFood("roti", 80, isWanted = false), ChosenFood("curd", 155)),
                items =
                    listOf(
                        ListedFood("milk", isAdded = true, tickedGrams = null),
                        ListedFood("onion", isAdded = false, tickedGrams = 200),
                        ListedFood("egg", isAdded = true, tickedGrams = 0),
                    ),
            )
        val needs = MealNeeds(mapOf("dal" to 2, "rajma" to 2), mapOf("roti" to 120, "curd" to 155))
        val new = old.madeAgain(needs, now, today, startsOver = false)
        assertEquals("Twice as much, as before", ChosenRecipe("dal", 4, plannedHalves = 2), new.recipes[0])
        assertEquals(
            setOf("rajma" to 2, "own" to 2),
            new.recipes
                .drop(1)
                .map { it.recipeId to it.halfServings }
                .toSet(),
        )
        assertEquals(listOf(false, true), new.foods.map { it.isWanted })
        assertEquals(old.items, new.items)
        val gone = old.madeAgain(MealNeeds(), now, today, startsOver = false)
        assertEquals(listOf("own"), gone.recipes.map { it.recipeId })

        val fresh = old.madeAgain(needs, now, today, startsOver = true)
        assertEquals(listOf("dal" to 2, "rajma" to 2), fresh.recipes.map { it.recipeId to it.halfServings })
        assertTrue(fresh.foods.all { it.isWanted })
        assertEquals("Without what is bought", old.items.take(1), fresh.items)
        assertFalse(old.isOver(today.plusDays(6)))
        assertTrue(old.isOver(today.plusDays(7)))
    }

    @Test
    fun `the kitchen knows everything that recipes and planned meals need`() {
        val planned = listOf(plan("dinner", part(roti, 80), part(rice, 100)))
        assertEquals(setOf(onion.id, oil.id, atta.id, rice.id), foodsToBuy(library, recipes, planned))
    }

    private fun kitchen(
        vararg recipes: Pair<Recipe, Int>,
        foods: List<ChosenFood> = emptyList(),
    ) = Kitchen(list = choice(recipes.map { (recipe, halves) -> ChosenRecipe(recipe.id, halves) }, foods))

    private fun choice(
        recipes: List<ChosenRecipe>,
        foods: List<ChosenFood>,
        items: List<ListedFood> = emptyList(),
    ) = ShoppingChoice(now, today, recipes, foods, items)

    private fun Kitchen.toBuy(on: LocalDate = today) = shoppingItems(library, recipes, on).toBuy

    private fun part(
        recipe: Recipe,
        halfServings: Int,
    ) = MealPart.OfRecipe(recipe.id, recipe, halfServings)

    private fun part(
        food: Food,
        grams: Int,
    ) = MealPart.OfFood(food.id, food, food.variants.last(), grams)

    private fun plan(
        id: String,
        vararg parts: MealPart,
        daysAhead: Long = 0,
    ) = PlannedMeal(
        id,
        today.plusDays(daysAhead),
        Meal.LUNCH,
        SetMeal(id, id, listOf(Meal.LUNCH), parts.toList(), true),
    )

    private fun ate(
        planned: PlannedMeal,
        at: Instant = now,
    ) = FoodEntry(
        id = planned.id,
        date = planned.date,
        eatenAt = at,
        meal = planned.meal,
        name = planned.dish.name,
        eaten = Eaten.OfFood(variantId = null, grams = 100),
        nutrition = Nutrition(),
        plannedMealId = planned.id,
    )
}
