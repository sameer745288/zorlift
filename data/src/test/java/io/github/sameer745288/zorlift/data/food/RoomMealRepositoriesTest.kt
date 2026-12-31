package io.github.sameer745288.zorlift.data.food

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.catalogue.MealImporter
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.DayWishes
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.MealSearch
import io.github.sameer745288.zorlift.domain.food.NewMeal
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.PriceList
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import io.github.sameer745288.zorlift.domain.food.SetMeal
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.domain.food.diet
import io.github.sameer745288.zorlift.domain.food.eaten
import io.github.sameer745288.zorlift.domain.food.hasSoyaChunks
import io.github.sameer745288.zorlift.domain.food.isEaten
import io.github.sameer745288.zorlift.domain.food.name
import io.github.sameer745288.zorlift.domain.food.nutrition
import io.github.sameer745288.zorlift.domain.food.pricesToEnter
import io.github.sameer745288.zorlift.domain.food.soaks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomMealRepositoriesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = ZorliftDatabase.inMemory(context)
    private val clock = Clock.fixed(Now, ZoneOffset.UTC)
    private val foods = RoomFoodRepository(context, db, clock)
    private val recipes = RoomRecipeRepository(context, db, clock, foods)
    private val meals = RoomMealRepository(context, db, clock, foods, recipes)
    private val plan = RoomMealPlanRepository(db, clock, meals, recipes)
    private val diary = RoomFoodDiaryRepository(db, clock)
    private val today = LocalDate.ofInstant(Now, ZoneOffset.UTC)

    @After
    fun close() = db.close()

    @Test
    fun `the app brings meals for every part of the day`() =
        runTest {
            val all = meals.all.first()
            assertEquals(15, all.size)
            assertEquals(Meal.entries.toSet(), all.flatMap { it.goodFor }.toSet())
            assertTrue(
                "Every value is known",
                all.none {
                    null in
                        it.nutrition.run { listOf(kcalTenths, proteinMilligrams, carbsMilligrams, fatMilligrams) }
                },
            )
            assertTrue(all.all { checkNotNull(it.nutrition.kcalTenths) in 1_500..8_000 })
            assertEquals(listOf("Rajma rice, curd"), all.filter { it.soaks.isNotEmpty() }.map { it.name })
            assertEquals(listOf(60), all.flatMap { it.soaks }.map { it.grams })
            assertEquals(2, all.count { it.hasSoyaChunks })
            assertEquals(
                listOf(
                    Diet.EGG to "Egg bhurji, 3 roti",
                    Diet.EGG to "2 boiled eggs",
                    Diet.NON_VEG to "Chicken curry, 3 roti",
                ),
                all.filter { it.diet != Diet.VEG }.map { it.diet to it.name },
            )
            val thali = all.single { it.id == "paneer-2-roti-and-dal" }
            assertEquals(listOf("Paneer", "Roti", "Dal"), thali.parts.map { it.name })
        }

    @Test
    fun `knows which prices the meals of the app need`() =
        runTest {
            val foods = foods.all.first()
            val meals = meals.all.first()
            val none = PriceList(foods, emptyList(), today)
            val vegetarian = pricesToEnter(meals, DietFilter.VEGETARIAN, foods, none)
            assertEquals(19, vegetarian.foods.size)
            assertEquals(11, vegetarian.missingForADay)
            assertEquals(21, pricesToEnter(meals, DietFilter.EVERYTHING, foods, none).foods.size)

            val eleven =
                vegetarian.missing
                    .take(
                        11,
                    ).map { FoodPrice(it.id, today, 10_000, SaleUnit.WEIGHT, 1_000, 1_000) }
            val known = PriceList(foods, eleven, today)
            assertEquals(0, pricesToEnter(meals, DietFilter.VEGETARIAN, foods, known).missingForADay)
            val day = MealSearch(meals, DietFilter.VEGETARIAN, known).bestDay(DayWishes(2_400, 100, rupees = 200))
            assertEquals(Meal.entries.toSet(), day?.meals?.keys)
        }

    @Test
    fun `an update without changes writes nothing`() =
        runTest {
            meals.all.first()
            val later = Clock.fixed(Now.plusSeconds(60), ZoneOffset.UTC)
            val text = context.assets.open("meals.json").use { it.readBytes().decodeToString() }
            MealImporter(db, later) { text }.update()
            assertTrue(db.meals().all().all { it.updatedAt == Now })
            MealImporter(db, later) { text.replace("Curd rice", "Dahi chawal") }.update()
            assertEquals(
                listOf("Dahi chawal"),
                db
                    .meals()
                    .all()
                    .filter { it.updatedAt != Now }
                    .map { it.name },
            )
        }

    @Test
    fun `an own meal comes first and can be changed`() =
        runTest {
            val own = ownMeal()
            assertTrue(meals.save(own))
            assertEquals(own, meals.all.first().first())
            val shorter = own.copy(name = "Dinner", parts = own.parts.drop(1))
            assertTrue(meals.save(shorter))
            assertEquals(shorter, meals.all.first().first())
            assertFalse(
                "One of the app",
                meals.save(
                    meals.all
                        .first()
                        .last()
                        .copy(name = "Mine"),
                ),
            )
            assertFalse("One of the app", meals.remove("curd-rice", today))
        }

    @Test
    fun `a day has one plan for a meal, and it can be another one later`() =
        runTest {
            val (first, second) = meals.all.first()
            assertTrue(plan.plan(today, Meal.DINNER, first))
            assertTrue(plan.plan(today.plusDays(1), Meal.LUNCH, first))
            assertTrue(plan.plan(today.minusDays(1), Meal.LUNCH, first))
            val curdRice = SingleRecipe(recipes.all.first().single { it.id == "curd-rice" })
            assertTrue(plan.plan(today, Meal.BREAKFAST, curdRice))
            assertTrue(plan.plan(today, Meal.DINNER, second))
            assertEquals(
                listOf(
                    Triple(today, Meal.BREAKFAST, curdRice),
                    Triple(today, Meal.DINNER, second),
                    Triple(today.plusDays(1), Meal.LUNCH, first),
                ),
                plan.since(today).first().map { Triple(it.date, it.meal, it.dish) },
            )
            assertTrue(plan.clear(listOf(plannedToday(Meal.DINNER).id)))
            assertFalse(plan.clear(listOf("no such plan")))
            assertEquals(2, plan.since(today).first().size)
        }

    @Test
    fun `a planned meal is eaten once, and planned again when it is taken back`() =
        runTest {
            val (meal, other) = meals.all.first()
            assertTrue(plan.plan(today, Meal.LUNCH, meal))
            val planned = plannedToday(Meal.LUNCH)
            val entries = planned.entries()

            assertTrue(plan.eat(planned.id, entries))
            assertFalse("Twice", plan.eat(planned.id, entries.map { it.copy(id = "again " + it.id) }))
            assertFalse("Another one", plan.plan(today, Meal.LUNCH, other))
            assertFalse(plan.clear(listOf(planned.id)))
            val logged = diary.since(today).first()
            assertEquals(entries.map { it.copy(plannedMealId = planned.id) }, logged)
            assertTrue(planned.isEaten(logged))

            assertTrue(diary.delete(entries.map { it.id }))
            assertEquals(listOf(planned), plan.since(today).first())
            assertTrue(plan.clear(listOf(planned.id)))
            assertFalse("Not on the plan", plan.eat(planned.id, entries))
            assertTrue(diary.since(today).first().isEmpty())
        }

    @Test
    fun `food that comes back does not count for another plan`() =
        runTest {
            val (meal, other) = meals.all.first()
            assertTrue(plan.plan(today, Meal.LUNCH, meal))
            val old = plannedToday(Meal.LUNCH)
            assertTrue(plan.eat(old.id, old.entries()))
            val logged = diary.since(today).first()
            assertTrue(diary.delete(logged.map { it.id }))
            assertTrue(plan.plan(today, Meal.LUNCH, other))

            assertTrue(diary.save(logged))
            val back = diary.since(today).first()
            assertEquals(logged.map { it.copy(plannedMealId = null) }, back)
            assertFalse(plannedToday(Meal.LUNCH).isEaten(back))
        }

    @Test
    fun `a removed meal goes off the coming days, but not off the day it was eaten`() =
        runTest {
            val own = ownMeal()
            assertTrue(meals.save(own))
            listOf(-1L, 0L, 1L).forEach { assertTrue(plan.plan(today.plusDays(it), Meal.LUNCH, own)) }
            assertTrue(plan.plan(today, Meal.DINNER, own))
            val lunch = plannedToday(Meal.LUNCH)
            assertTrue(plan.eat(lunch.id, lunch.entries()))

            assertTrue(meals.remove(own.id, today))
            assertFalse(meals.all.first().any { it.isOwn })
            assertEquals(
                listOf(today.minusDays(1), today),
                plan.since(today.minusDays(7)).first().map { it.date },
            )
        }

    @Test
    fun `a meal keeps a recipe that was removed`() =
        runTest {
            val recipe =
                recipes.all.first().first().copy(
                    id = "own",
                    isOwn = true,
                    ingredients = emptyList(),
                    steps = emptyList(),
                )
            assertTrue(recipes.save(recipe))
            val meal = ownMeal().copy(parts = listOf(MealPart.OfRecipe("part", recipe, halfServings = 3)))
            assertTrue(meals.save(meal))
            assertTrue(recipes.remove("own"))
            assertEquals(meal, meals.all.first().first())
        }

    private suspend fun ownMeal(): SetMeal {
        val all = meals.all.first()
        val rajma = all.single { it.id == "rajma-rice-and-curd" }
        return rajma.copy(
            id = "own",
            name = "Hostel lunch",
            goodFor = listOf(Meal.LUNCH, Meal.DINNER),
            parts =
                rajma.parts.map {
                    when (it) {
                        is MealPart.OfFood -> it.copy(id = "own " + it.id)
                        is MealPart.OfRecipe -> it.copy(id = "own " + it.id)
                    }
                },
            isOwn = true,
            copiedFromId = rajma.id,
        )
    }

    @Test
    fun `filling the plan leaves what is on it, and can be taken back`() =
        runTest {
            val (first, second) = meals.all.first()
            val tomorrow = today.plusDays(1)
            assertTrue(plan.plan(today, Meal.DINNER, first))
            val new = listOf(NewMeal(today, Meal.DINNER, second), NewMeal(tomorrow, Meal.LUNCH, second))
            val ids = checkNotNull(plan.fill(new + NewMeal(tomorrow, Meal.DINNER, first)))
            val planned = plan.since(today).first()
            assertEquals(first, planned.first().dish)
            assertEquals(planned.drop(1).map { it.id }, ids)

            assertTrue(plan.eat(ids.first(), planned[1].entries()))
            assertTrue(plan.clear(ids))
            assertEquals("The eaten one stays", ids.take(1), plan.since(tomorrow).first().map { it.id })
            assertFalse(plan.clear(ids))
            val unknown = second.copy(id = "no such meal")
            assertNull(plan.fill(listOf(NewMeal(today, Meal.LUNCH, first), NewMeal(today, Meal.SNACK, unknown))))
            assertEquals("All of it or nothing", 1, plan.since(today).first().count { it.date == today })
        }

    private suspend fun plannedToday(meal: Meal) =
        plan.since(today).first().single {
            it.date == today &&
                it.meal == meal
        }

    private fun PlannedMeal.entries() =
        dish.parts.mapIndexed { index, part ->
            FoodEntry(part.id, date, Now + index, meal, part.name, part.eaten, part.nutrition)
        }

    private operator fun Instant.plus(index: Int) = plusMillis(index.toLong())
}
