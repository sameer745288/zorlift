package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MostEatenTest {
    @Test
    fun `what is eaten most comes first, with the amount of the last time`() {
        val rice = Eaten.OfFood("rice", grams = 150)
        val dal = Eaten.OfRecipe("dal", halfServings = 2)
        val egg = Eaten.OfFood("egg", grams = 50)
        val unlisted = Eaten.OfFood(null, grams = 80)
        val eaten =
            listOf(
                rice.copy(grams = 200),
                dal.copy(halfServings = 3),
                dal,
                egg,
                unlisted,
                unlisted,
                unlisted,
                rice,
                dal,
            )
        assertEquals(listOf(dal, rice, egg), eaten.map(::entry).mostEaten())
    }

    private fun entry(eaten: Eaten) =
        FoodEntry("", LocalDate.ofEpochDay(0), Instant.EPOCH, Meal.LUNCH, "", eaten, Nutrition())
}
