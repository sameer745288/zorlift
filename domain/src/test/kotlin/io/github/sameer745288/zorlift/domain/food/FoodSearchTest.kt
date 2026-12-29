package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Test

class FoodSearchTest {
    private val foods =
        listOf(
            food("Rice", "chawal"),
            food("Brown rice"),
            food("Toor dal", "arhar dal, tur dal"),
            food("Paneer"),
            food("Palak paneer"),
            food("Cauliflower", "phool gobi"),
            food("Mashed potato"),
            food("Crème fraîche"),
        )

    @Test
    fun `finds a part of a word, and what starts with it comes first`() {
        assertEquals(listOf("Rice", "Brown rice"), find("ric"))
        assertEquals(listOf("Paneer", "Palak paneer"), find("PANEER"))
        assertEquals(listOf("Mashed potato"), find("tato"))
        assertEquals(emptyList<String>(), find("soya chaap"))
        assertEquals(foods.map { it.name }, find("  "))
    }

    @Test
    fun `finds other names and the usual ways to spell them`() {
        assertEquals(listOf("Rice"), find("chaval"))
        assertEquals(listOf("Toor dal"), find("daal"))
        assertEquals(listOf("Toor dal"), find("dal arhar"))
        assertEquals(listOf("Paneer", "Palak paneer"), find("panir"))
        assertEquals(listOf("Cauliflower"), find("ful gobhi"))
        assertEquals(listOf("Crème fraîche"), find("creme fraiche"))
    }

    private fun find(text: String) = foods.search(text).map { it.name }

    private fun food(
        name: String,
        otherNames: String = "",
    ) = Food(name, name, otherNames.split(", ").filter { it.isNotEmpty() }, null, Diet.VEG, emptyList(), isOwn = false)
}
