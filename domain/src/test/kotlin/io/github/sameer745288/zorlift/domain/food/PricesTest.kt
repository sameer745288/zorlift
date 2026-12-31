package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PricesTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val onion = food("Onion", Nutrition(400))
    private val paneer = food("Paneer", Nutrition(3_000, proteinMilligrams = 18_900))
    private val atta = food("Atta", Nutrition(3_400))
    private val roti = food("Roti", Nutrition(2_990)).copy(madeFromId = atta.id)
    private val milk =
        food(
            "Milk",
            Nutrition(610, proteinMilligrams = 3_200),
        ).copy(soldBy = SoldBy(SaleUnit.LITRE, grams = 1_030))
    private val egg =
        food("Egg", Nutrition(1_430)).run {
            val raw = variants.single().copy(form = FoodForm.RAW, portions = listOf(FoodPortion("egg", "eggs", 50)))
            val boiled = raw.copy(id = "egg-cooked", form = FoodForm.COOKED, nutrition = Nutrition(1_550))
            copy(variants = listOf(raw, boiled), soldBy = SoldBy(SaleUnit.PORTION, grams = 50))
        }
    private val omelette = food("Omelette", Nutrition(1_540), FoodPortion("egg", "eggs", 61)).copy(madeFromId = egg.id)
    private val foods = listOf(onion, paneer, atta, roti, milk, egg, omelette)
    private val bhurji = recipe("Bhurji", paneer to 160, onion to 100)

    @Test
    fun `a price is for a kilo, a litre or a piece`() {
        assertEquals("Rs 80 for 200 g", 40_000, paneer.paid(8_000, 200).paisePerUnit)
        val litre = milk.paid(2_900, 500)
        assertEquals(5_800, litre.paisePerUnit)
        assertEquals("Half a litre", 515, litre.grams)
        val dozen = egg.paid(8_400, 12)
        assertEquals(700, dozen.paisePerUnit)
        assertEquals(600, dozen.grams)
    }

    @Test
    fun `a serving costs its part of every ingredient`() {
        val prices = prices(paneer.paid(8_000, 200), onion.paid(3_000, 1_000))
        assertEquals("80 g paneer and 50 g onion", 3_200 + 150, prices.costOf(bhurji))
        assertEquals(6_700, prices.costOf(MealPart.OfRecipe("", bhurji, halfServings = 4)))
    }

    @Test
    fun `one missing price makes the dish unknown, and not cheaper`() {
        val prices = prices(paneer.paid(8_000, 200))
        assertNull(prices.costOf(bhurji))
        assertEquals(listOf("Onion"), prices.withoutPrice(SingleRecipe(bhurji)).map { it.name })
        assertFalse(prices.isEmpty)
        assertTrue(prices().isEmpty)
        val total = listOf(1_000, null, 500).totalCost()
        assertEquals(CostTotal(1_500, withoutPrice = 1), total)
        assertFalse(total.isUnknown)
        assertTrue(listOf<Int?>(null).totalCost().isUnknown)
    }

    @Test
    fun `roti costs its flour, and a boiled egg is one egg`() {
        val prices = prices(atta.paid(4_500, 1_000), egg.paid(8_400, 12))
        assertEquals("40 g roti from 35 g flour", 158, prices.costOf(roti, roti.variants.single(), 40))
        assertEquals("Two eggs", 1_400, prices.costOf(egg, egg.variants.last(), 100))
        assertEquals("Of two eggs", 1_400, prices.costOf(omelette, omelette.variants.single(), 122))
        assertEquals("The price of roti itself does not count", listOf("Atta"), withoutPrice(roti))
    }

    @Test
    fun `knows which protein is the cheapest`() {
        assertNull(prices().cheapestProtein())
        val milkPrice = milk.paid(5_800, 1_000)
        assertEquals(milk, prices(milkPrice, paneer.paid(40_000, 1_000)).cheapestProtein())
        assertEquals(paneer, prices(milkPrice, paneer.paid(20_000, 1_000)).cheapestProtein())
        assertNull("Nobody knows the protein of an onion", prices(onion.paid(3_000, 1_000)).cheapestProtein())
    }

    @Test
    fun `can look ahead at a new price`() {
        val prices = prices(milk.paid(5_800, 1_000))
        assertEquals(6_000, prices.with(milk.paid(6_000, 1_000)).priceOf(milk.id)?.paise)
        assertEquals("Nothing is changed yet", 5_800, prices.priceOf(milk.id)?.paise)
        assertNull(prices.with(milk.paid(6_000, 1_000).copy(since = LocalDate.MAX)).priceOf(egg.id))
    }

    @Test
    fun `what was eaten costs what it was made of`() {
        val prices = prices(paneer.paid(8_000, 200), onion.paid(3_000, 1_000), egg.paid(8_400, 12))
        assertEquals(700, prices.costOf(Eaten.OfFood("egg-cooked", grams = 50), emptyList()))
        assertEquals(1_675, prices.costOf(Eaten.OfRecipe(bhurji.id, halfServings = 1), listOf(bhurji)))
        assertNull("The recipe is gone", prices.costOf(Eaten.OfRecipe(bhurji.id, halfServings = 1), emptyList()))
        assertNull("The food is gone", prices.costOf(Eaten.OfFood(variantId = null, grams = 50), emptyList()))
    }

    @Test
    fun `a new price counts from its day on`() {
        val prices = arrayOf(onion.paid(3_000, 1_000, today.minusDays(40)), onion.paid(5_000, 1_000))
        assertEquals(500, prices(*prices).costOf(onion, onion.variants.single(), 100))
        val yesterday = PriceList(foods, prices.toList(), today.minusDays(1))
        assertEquals(300, yesterday.costOf(onion, onion.variants.single(), 100))
        assertNull(PriceList(foods, prices.toList(), today.minusDays(41)).priceOf(onion.id))
    }

    private fun withoutPrice(food: Food): List<String> {
        val part = MealPart.OfFood("", food, food.variants.single(), grams = 40)
        return prices().withoutPrice(SetMeal("", "", emptyList(), listOf(part), isOwn = true)).map { it.name }
    }

    private fun prices(vararg prices: FoodPrice) = PriceList(foods, prices.toList(), today)

    private fun Food.paid(
        paise: Int,
        amount: Int,
        since: LocalDate = today,
    ) = FoodPrice(id, since, paise, soldBy?.unit ?: SaleUnit.WEIGHT, amount, gramsOf(amount))
}
