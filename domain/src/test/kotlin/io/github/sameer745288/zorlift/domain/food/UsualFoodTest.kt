package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class UsualFoodTest {
    @Test
    fun `what is eaten most comes first, with the amount of the last time`() {
        val entries =
            listOf(entry("rice", 200), entry("egg", 50), entry(null, 80), entry("rice", 150), entry("curd", 155))
        assertEquals(
            listOf(UsualFood("rice", 150), UsualFood("curd", 155), UsualFood("egg", 50)),
            entries.usualFoods(),
        )
    }

    private fun entry(
        variantId: String?,
        grams: Int,
    ) = FoodEntry("", LocalDate.EPOCH, Instant.EPOCH, Meal.LUNCH, "", Eaten.OfFood(variantId, grams), Nutrition())
}
