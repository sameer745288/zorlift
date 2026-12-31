package io.github.sameer745288.zorlift.budget

import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.RiceTwice
import io.github.sameer745288.zorlift.meals.plannedMeal
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeFoodRepository
import io.github.sameer745288.zorlift.nutrition.FoodLog
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.Roti
import io.github.sameer745288.zorlift.nutrition.eaten
import io.github.sameer745288.zorlift.recipe.FakeRecipeRepository
import io.github.sameer745288.zorlift.recipe.PlainRice
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

class PriceBookTest {
    private val zone = ZoneId.systemDefault()
    private val now = LocalDateTime.of(2026, 12, 31, 12, 0)
    private val today = now.toLocalDate()
    private val clock = Clock.fixed(now.atZone(zone).toInstant(), zone)
    private val yesterday = eaten("old", now.minusDays(1), Meal.LUNCH, Rice, grams = 200).copy(paise = 300)
    private val diary = FakeFoodDiaryRepository(yesterday)
    private val prices = FakePriceRepository(Rice.price(60))
    private val book =
        priceBook(diary, clock, prices, FakeFoodRepository(Rice, Roti), FakeRecipeRepository(PlainRice))
    private val lunch = plannedMeal(today, Meal.LUNCH, RiceTwice)
    private val log = FoodLog(diary, FakeMealPlanRepository(diary, lunch), book, clock)

    @Test
    fun `what is eaten keeps what it costs today`() =
        runTest {
            assertTrue(log.add(Rice, Rice.variants.first(), grams = 100, Meal.DINNER))
            assertTrue(log.add(Roti, Roti.variants.single(), grams = 80, Meal.DINNER))
            assertEquals("Nobody knows about the roti", listOf(600, null), costs())
            assertTrue(log.eat(lunch))
            assertEquals("The recipe, and 36 g of raw rice", listOf(900, 214), costs().drop(2))
        }

    @Test
    fun `the same as yesterday costs what it costs today`() =
        runTest {
            assertTrue(log.copyToToday(listOf(yesterday), Meal.LUNCH))
            assertEquals(listOf(427), costs())
            assertEquals(
                300,
                diary.entries.value
                    .first { it.id == "old" }
                    .paise,
            )
        }

    @Test
    fun `a new price also counts for what was eaten today`() =
        runTest {
            log.add(Rice, Rice.variants.first(), grams = 100, Meal.LUNCH)
            log.add(Roti, Roti.variants.single(), grams = 80, Meal.LUNCH)
            assertTrue(book.save(Roti.price(100, since = today)))
            assertEquals(setOf(600, 800), costs().toSet())
            assertTrue(book.save(Rice.price(50, since = today)))
            assertEquals(setOf(500, 800), costs().toSet())
            assertEquals(
                "Yesterday keeps its own",
                300,
                diary.entries.value
                    .first { it.id == "old" }
                    .paise,
            )

            prices.canSave = false
            assertFalse(book.save(Rice.price(40, since = today)))
            assertEquals(setOf(500, 800), costs().toSet())
        }

    @Test
    fun `an entry of a removed food keeps its cost`() =
        runTest {
            val gone =
                eaten(
                    "gone",
                    now,
                    Meal.LUNCH,
                    Rice,
                    grams = 100,
                ).copy(eaten = Eaten.OfFood(null, 100), paise = 900)
            diary.save(listOf(gone))
            book.save(Rice.price(50, since = today))
            assertEquals(listOf(900), costs())
            assertNull(book.price(listOf(gone)).single().paise)
        }

    private fun costs(): List<Int?> =
        diary.entries.value
            .filter { it.date == today }
            .map(FoodEntry::paise)
}
