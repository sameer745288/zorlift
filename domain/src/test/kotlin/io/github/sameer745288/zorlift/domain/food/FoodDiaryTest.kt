package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class FoodDiaryTest {
    @Test
    fun `an amount takes its share of 100 g`() {
        val rice =
            Nutrition(kcalTenths = 1_300, proteinMilligrams = 2_690, carbsMilligrams = 28_170, fatMilligrams = null)
        assertEquals(
            Nutrition(kcalTenths = 1_950, proteinMilligrams = 4_035, carbsMilligrams = 42_255, fatMilligrams = null),
            rice.of(150),
        )
        assertEquals("Half a tenth goes up", 1, Nutrition(kcalTenths = 1).of(50).kcalTenths)
    }

    @Test
    fun `a total says what it had to leave out`() {
        val total =
            listOf(
                entry(Nutrition(1_950, 4_000, 42_000, 400)),
                entry(Nutrition(800, 6_000, null, null)),
                entry(Nutrition(kcalTenths = 100)),
            ).total()
        assertEquals(Nutrition(2_850, 10_000, 42_000, 400), total.nutrition)
        assertEquals(listOf(0, 1, 2, 2), total.run { listOf(withoutKcal, withoutProtein, withoutCarbs, withoutFat) })
        assertEquals("Nothing eaten is 0", Nutrition(0, 0, 0, 0), emptyList<FoodEntry>().total().nutrition)
        assertNull("Nobody knows", listOf(entry(Nutrition())).total().nutrition.kcalTenths)
    }

    @Test
    fun `the meal follows the clock`() {
        assertEquals(
            listOf(Meal.DINNER, Meal.BREAKFAST, Meal.LUNCH, Meal.SNACK, Meal.DINNER),
            listOf("03:59", "04:00", "11:00", "16:00", "19:00").map { Meal.at(LocalTime.parse(it)) },
        )
    }

    @Test
    fun `a plan made in the middle of the night begins with breakfast`() {
        assertEquals(
            listOf(Meal.BREAKFAST, Meal.BREAKFAST, Meal.LUNCH, Meal.DINNER),
            listOf("03:59", "04:00", "11:00", "23:59").map { Meal.stillToComeAt(LocalTime.parse(it)) },
        )
    }

    @Test
    fun `nothing holds more than its own weight`() {
        assertTrue(Nutrition().fitsIn100Grams)
        assertTrue(Nutrition(9_000, 0, 0, 100_000).fitsIn100Grams)
        assertFalse(Nutrition(proteinMilligrams = 60_000, carbsMilligrams = 41_000).fitsIn100Grams)
        assertFalse("Kilojoules typed as calories", Nutrition(kcalTenths = 25_000).fitsIn100Grams)
    }

    private fun entry(nutrition: Nutrition) =
        FoodEntry(
            "id",
            LocalDate.ofEpochDay(0),
            Instant.EPOCH,
            Meal.LUNCH,
            "Food",
            Eaten.OfFood(variantId = null, grams = 100),
            nutrition,
        )
}
