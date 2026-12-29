package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeTest {
    private val soya = food("Soya chunks", Nutrition(3_270, 51_460, 33_920, 1_220))
    private val onion = food("Onion", Nutrition(400, 1_100, 9_340, 100), FoodPortion("medium", "medium", 110))
    private val oil =
        food(
            "Sunflower oil",
            Nutrition(8_840, 0, 0, 100_000),
            FoodPortion("tablespoon", "tablespoons", 14),
            FoodPortion("teaspoon", "teaspoons", 5),
        )
    private val curry = recipe("Soya chunk curry", soya to 100, onion to 100, oil to 15, cookedGrams = 460)

    @Test
    fun `a serving is the sum of the ingredients divided by the servings`() {
        // 327 + 40 + 132.6 kcal for two.
        assertEquals(Nutrition(2_498, 26_280, 21_630, 8_160), curry.serving)
        assertEquals(230, curry.servingGrams)
        assertNull(curry.copy(cookedGrams = null).servingGrams)
    }

    @Test
    fun `what one ingredient does not know, the serving does not know`() {
        val chaap = food("Soya chaap", Nutrition(kcalTenths = 1_500))
        assertEquals(Nutrition(kcalTenths = 950), recipe("Chaap", chaap to 100, onion to 100).serving)
        assertEquals(Nutrition(), recipe("Nothing in it yet").serving)
    }

    @Test
    fun `one egg makes a recipe one with eggs`() {
        val egg = food("Egg", Nutrition()).copy(diet = Diet.EGG)
        assertEquals(Diet.EGG, recipe("Fried rice", onion to 100, egg to 50, soya to 50).ingredients.diet)
        assertEquals(Diet.VEG, curry.ingredients.diet)
        assertNull(emptyList<Ingredient>().diet)
    }

    @Test
    fun `cooking for more people needs more`() {
        assertEquals(listOf(8, 15, 23, 60), listOf(1, 2, 3, 8).map { curry.gramsFor(curry.ingredients.last(), it) })
    }

    @Test
    fun `a household amount is in halves and only given when it is close`() {
        val medium = onion.variants.single().portions
        assertEquals(PortionCount(medium.single(), halves = 2), medium.closestTo(100))
        assertEquals(PortionCount(medium.single(), halves = 3), medium.closestTo(165))
        assertEquals(PortionCount(medium.single(), halves = 1), medium.closestTo(60))
        assertNull("Between a half and a whole", medium.closestTo(80))
        assertNull(medium.closestTo(5))
        val sizes = medium + FoodPortion("small", "small", 70)
        assertEquals("Rather one than one and a half", medium.single(), sizes.closestTo(100)?.portion)
        val spoons = oil.variants.single().portions
        assertEquals(PortionCount(spoons.last(), halves = 4), spoons.closestTo(10))
        assertEquals("Three small spoons are closer than a large one", spoons.last(), spoons.closestTo(15)?.portion)
    }

    @Test
    fun `filters look at one serving`() {
        val quick = recipe("Onion", onion to 100, minutes = 10).copy(isSaved = true)
        val own = curry.copy(isOwn = true)
        val all = listOf(quick, own)
        val expected =
            mapOf(
                RecipeFilter.ALL to all,
                RecipeFilter.HIGH_PROTEIN to listOf(own),
                RecipeFilter.QUICK to listOf(quick),
                RecipeFilter.SAVED to listOf(quick),
                RecipeFilter.OWN to listOf(own),
            )
        assertEquals(expected, RecipeFilter.entries.associateWith { all.filter(it::fits) })
    }

    @Test
    fun `the search also finds a recipe by what is in it`() {
        val salad = recipe("Kachumber", onion to 100)
        val soup = recipe("Onion soup", onion to 200)
        assertEquals(listOf(soup, salad, curry), listOf(salad, curry, soup).search("onion"))
        assertEquals(listOf(curry), listOf(salad, curry, soup).search("soya oil"))
    }

    @Test
    fun `tonight gets the most protein that fits`() {
        val chilla = curry.copy(name = "Chilla", goodFor = listOf(Meal.BREAKFAST))
        val rajma = curry.copy(name = "Rajma", ingredients = curry.ingredients.map { it.copy(soaksOvernight = true) })
        val onions = recipe("Onions", onion to 200)
        val eggs = curry.copy(name = "Eggs", diet = Diet.EGG, servings = 1)
        val all = listOf(chilla, rajma, onions, eggs, curry)
        assertEquals(curry, all.fitsTonight(kcalLeft = 588, DietFilter.EVERYTHING))
        assertEquals(onions, all.fitsTonight(kcalLeft = 249, DietFilter.EVERYTHING))
        assertEquals(eggs, all.fitsTonight(kcalLeft = 588, DietFilter.WITH_EGGS))
        assertNull(all.fitsTonight(kcalLeft = 30, DietFilter.EVERYTHING))
        assertNull(all.fitsTonight(kcalLeft = -200, DietFilter.EVERYTHING))
    }

    private fun food(
        name: String,
        nutrition: Nutrition,
        vararg portions: FoodPortion,
    ) = Food(
        id = name,
        name = name,
        otherNames = emptyList(),
        detail = null,
        diet = Diet.VEG,
        variants = listOf(FoodVariant(name, FoodForm.AS_SOLD, nutrition, portions.toList())),
        isOwn = false,
    )

    private fun recipe(
        name: String,
        vararg ingredients: Pair<Food, Int>,
        minutes: Int = 25,
        cookedGrams: Int? = null,
    ) = Recipe(
        id = name,
        name = name,
        diet = Diet.VEG,
        servings = 2,
        minutes = minutes,
        goodFor = listOf(Meal.DINNER),
        toTaste = null,
        cookedGrams = cookedGrams,
        ingredients = ingredients.map { (food, grams) -> Ingredient(food.id, food, food.variants.single(), grams) },
        steps = emptyList(),
        isSaved = false,
        isOwn = false,
        copiedFromId = null,
    )
}
