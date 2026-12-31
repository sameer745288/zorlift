package io.github.sameer745288.zorlift.data.food

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.data.catalogue.FoodImporter
import io.github.sameer745288.zorlift.data.database.Now
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DatedBudget
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.Diet
import io.github.sameer745288.zorlift.domain.food.DietFilter
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.Eaten
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodPrice
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.NewFood
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.SaleUnit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RoomFoodRepositoriesTest {
    private val db = ZorliftDatabase.inMemory(ApplicationProvider.getApplicationContext<Context>())
    private val clock = Clock.fixed(Now, ZoneOffset.UTC)
    private val foods = RoomFoodRepository(db, clock, FoodImporter(db, clock) { """{"foods": []}""" })
    private val diary = RoomFoodDiaryRepository(db, clock)
    private val today = LocalDate.ofInstant(Now, ZoneOffset.UTC)

    @After
    fun close() = db.close()

    @Test
    fun `an own food keeps what is unknown and can be eaten`() =
        runTest {
            val id = foods.create(NewFood(" Soya chaap ", Diet.VEG, Nutrition(kcalTenths = 1_500)))
            assertNotNull(id)
            val food = foods.all.first().single()
            assertEquals(listOf<Any?>(id, "Soya chaap", true), listOf<Any?>(food.id, food.name, food.isOwn))
            assertEquals(Nutrition(kcalTenths = 1_500), food.variants.single().nutrition)

            val entry = entry("1", today, variantId = food.variants.single().id).copy(paise = 1_250)
            assertTrue(diary.save(listOf(entry)))
            assertEquals(listOf(entry), diary.since(today).first())
        }

    @Test
    fun `saving again replaces an entry, and all of it is saved or nothing`() =
        runTest {
            val lunch = entry("1", today)
            val before = entry("2", today.minusDays(1))
            assertTrue(diary.save(listOf(lunch, before)))
            assertTrue(diary.save(listOf(lunch.copy(eaten = Eaten.OfFood(variantId = null, grams = 250)))))
            assertEquals(
                listOf(before, lunch.copy(eaten = Eaten.OfFood(variantId = null, grams = 250))),
                diary.since(today.minusDays(1)).first(),
            )
            assertEquals(
                listOf(lunch.copy(eaten = Eaten.OfFood(variantId = null, grams = 250))),
                diary.since(today).first(),
            )

            assertFalse(diary.save(listOf(entry("3", today), entry("4", today, variantId = "no such food"))))
            assertEquals(1, diary.since(today).first().size)

            assertTrue(diary.delete(listOf("1", "2")))
            assertFalse("Already gone", diary.delete(listOf("1")))
        }

    @Test
    fun `new targets start today and leave earlier days as they were`() =
        runTest {
            val first = DailyTargets(kcal = 2_750, proteinGrams = 115, fatGrams = 75)
            val nextWeek = Clock.offset(clock, Duration.ofDays(7))
            assertTrue(targets().change(DailyTargets(kcal = 2_000)))
            assertTrue("The same day has one", targets().change(first))
            assertTrue(targets(nextWeek).change(DailyTargets(kcal = 2_600)))
            assertEquals(
                listOf(DatedTargets(today, first), DatedTargets(today.plusDays(7), DailyTargets(kcal = 2_600))),
                targets().all.first(),
            )
        }

    @Test
    fun `a new price leaves the one before, and the same day has one`() =
        runTest {
            val prices = RoomPriceRepository(db, clock)
            val food = checkNotNull(foods.create(NewFood("Atta", Diet.VEG, Nutrition())))
            val first = FoodPrice(food, today.minusDays(9), 4_500, SaleUnit.WEIGHT, amount = 1_000, grams = 1_000)
            val typo = first.copy(since = today, paise = 50_000)
            assertTrue(prices.save(listOf(first)) && prices.save(listOf(typo)))
            assertTrue(prices.save(listOf(typo.copy(paise = 5_000))))
            assertEquals(listOf(first, typo.copy(paise = 5_000)), prices.all.first())
            assertFalse("Nobody knows that food", prices.save(listOf(first.copy(foodId = "no such food"))))

            assertTrue(prices.remove(food))
            assertFalse("Already gone", prices.remove(food))
            assertEquals(emptyList<FoodPrice>(), prices.all.first())
        }

    @Test
    fun `a new budget starts today and leaves earlier weeks as they were`() =
        runTest {
            val month = FoodBudget(3_600, DietFilter.WITH_EGGS)
            val nextWeek = Clock.offset(clock, Duration.ofDays(7))
            assertTrue(budgets().change(FoodBudget(3_000)) && budgets().change(month))
            assertTrue(budgets(nextWeek).change(month.copy(rupeesAMonth = null)))
            assertEquals(
                listOf(DatedBudget(today, month), DatedBudget(today.plusDays(7), month.copy(rupeesAMonth = null))),
                budgets().all.first(),
            )
        }

    @Test
    fun `water is added, corrected and taken back`() =
        runTest {
            val water = RoomWaterRepository(db, clock)
            val glass = Drink("1", today, Now, millilitres = 250)
            val before = Drink("2", today.minusDays(1), Now.minus(Duration.ofDays(1)), millilitres = 500)
            assertTrue(water.save(glass) && water.save(before))
            assertEquals(listOf(before, glass), water.since(today.minusDays(1)).first())
            assertTrue(water.save(glass.copy(millilitres = 300)))
            assertEquals(listOf(glass.copy(millilitres = 300)), water.since(today).first())
            assertTrue(water.delete("1"))
            assertFalse("Already gone", water.delete("1"))
        }

    private fun budgets(clock: Clock = this.clock) = RoomBudgetRepository(db, clock) { ZoneOffset.UTC }

    private fun targets(clock: Clock = this.clock) = RoomTargetRepository(db, clock) { ZoneOffset.UTC }

    private fun entry(
        id: String,
        date: LocalDate,
        variantId: String? = null,
    ) = FoodEntry(
        id,
        date,
        Instant.EPOCH,
        Meal.LUNCH,
        "Rice",
        Eaten.OfFood(variantId, grams = 200),
        Nutrition(kcalTenths = 2_600),
    )
}
