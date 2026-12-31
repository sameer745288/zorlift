package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** With the sample meals and prices of the design. */
class MealSearchTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val soya = food("soya-chunks", Nutrition(0, 0))
    private val rajma = food("Rajma", Nutrition(0, 0))
    private val prices = mutableListOf(price(soya, 0), price(rajma, 0))
    private val foods = mutableListOf(soya, rajma)

    private val chilla = meal("Besan chilla and curd", Meal.BREAKFAST, 637, 32, 27)
    private val oats = meal("Peanut banana oats", Meal.BREAKFAST, 597, 25, 33)
    private val eggBhurji = meal("Egg bhurji, 3 roti", Meal.BREAKFAST, 652, 32, 30, Diet.EGG)
    private val soyaLunch = meal("Soya chunk curry, 4 roti", Meal.LUNCH, 710, 43, 19, hasSoya = true)
    private val rajmaRice = meal("Rajma rice, curd", Meal.LUNCH, 695, 28, 31, soaks = true)
    private val dalRice = meal("Dal tadka, rice, curd", Meal.LUNCH, 628, 23, 24)
    private val curdRice = meal("Curd rice", Meal.LUNCH, 525, 16, 20)
    private val milk = meal("Milk, banana, peanuts", Meal.SNACK, 465, 18, 28)
    private val chaat = meal("Moong sprout chaat", Meal.SNACK, 184, 11, 22)
    private val eggs = meal("2 boiled eggs", Meal.SNACK, 156, 13, 14, Diet.EGG)
    private val thali = meal("Paneer, 2 roti, dal", Meal.DINNER, 585, 32, 41)
    private val paneer = meal("Paneer bhurji, 2 roti", Meal.DINNER, 519, 24, 39)
    private val dal = meal("Dal tadka, 3 roti", Meal.DINNER, 617, 26, 18)
    private val soyaDinner = meal("Soya chunk curry, 3 roti", Meal.DINNER, 592, 39, 17, hasSoya = true)
    private val chicken = meal("Chicken curry, 3 roti", Meal.DINNER, 666, 49, 56, Diet.NON_VEG)
    private val meals =
        listOf(chilla, oats, eggBhurji, soyaLunch, rajmaRice, dalRice, curdRice, milk, chaat, eggs, thali, paneer) +
            listOf(dal, soyaDinner, chicken)
    private val wishes = DayWishes(kcal = 2_400, proteinGrams = 130, rupees = 120)

    @Test
    fun `finds the day of the design`() {
        val day = checkNotNull(search().bestDay(wishes))
        assertEquals(listOf(chilla, soyaLunch, milk, thali), day.meals.values.toList())
        assertEquals(11_500, day.paise)
        assertEquals(125_000, day.proteinMilligrams)
        assertEquals(23_970, day.nutrition.kcalTenths)
    }

    @Test
    fun `stays within the limit and the diet, and has soya once`() {
        listOf(90, 100, 110, 150, null).forEach { rupees ->
            val day = checkNotNull(search().bestDay(wishes.copy(rupees = rupees)))
            assertTrue("Rs $rupees", checkNotNull(day.paise) <= (rupees ?: 1_000) * 100)
            assertTrue(day.meals.values.all { it.diet == Diet.VEG })
            assertTrue(day.meals.values.count { it.hasSoyaChunks } <= 1)
        }
        assertNull("The cheapest day costs Rs 86", search().bestDay(wishes.copy(rupees = 85)))
        assertEquals(8_600, search().cheapestDay()?.paise)
    }

    @Test
    fun `a meal without a price only counts when prices do not matter`() {
        val known = PriceList(foods, prices.filter { it.foodId != thali.name }, today)
        val withPrices = MealSearch(meals, DietFilter.VEGETARIAN, known)
        assertFalse(thali in checkNotNull(withPrices.bestDay(wishes)).meals.values)
        val without = MealSearch(meals, DietFilter.VEGETARIAN, prices = null)
        val day = checkNotNull(without.bestDay(wishes))
        assertTrue(thali in day.meals.values)
        assertNull(day.paise)
    }

    @Test
    fun `offers the cheaper dinner only while there is enough protein`() {
        val day = checkNotNull(search().bestDay(wishes))
        assertNull("119 g is too little for 130", search().saving(day, wishes))
        val saving = checkNotNull(search().saving(day, wishes.copy(proteinGrams = 120)))
        assertEquals(Saving(Meal.DINNER, dal, paise = 2_300, proteinMilligrams = 6_000), saving)
    }

    @Test
    fun `of two equal days the one from the kitchen wins`() {
        val twin = meal("Paneer from home", Meal.DINNER, 585, 32, 41)
        val home = MealSearch(meals + twin, DietFilter.VEGETARIAN, priceList(), atHome = setOf(twin.name), foods)
        assertEquals(twin, home.bestDay(wishes)?.meals?.get(Meal.DINNER))
        val none = MealSearch(meals + twin, DietFilter.VEGETARIAN, priceList(), foods = foods)
        assertEquals(thali, none.bestDay(wishes)?.meals?.get(Meal.DINNER))
    }

    @Test
    fun `says what helps when there is too little protein`() {
        val short = answer(wishes.copy(proteinGrams = 125, rupees = 90)) as DayAnswer.TooLittleProtein
        assertTrue(short.wouldMoneyHelp)
        val spend = short.ways.filterIsInstance<Way.Spend>().single()
        assertEquals("The first ten rupees that are enough", 100, spend.rupeesADay)
        assertTrue(spend.day.proteinMilligrams >= 118_750)
        assertTrue(Way.OwnMeal in short.ways)

        val never = answer(wishes.copy(proteinGrams = 140)) as DayAnswer.TooLittleProtein
        assertFalse("No vegetarian day has that much", never.wouldMoneyHelp)
        assertEquals(Way.AimLower(125), never.ways.last())
        val far = answer(wishes.copy(proteinGrams = 200)) as DayAnswer.TooLittleProtein
        assertEquals("125 g is no small step down from 200", listOf(Way.OwnMeal), far.ways)
    }

    @Test
    fun `offers another diet only when it reaches the target`() {
        val more = wishes.copy(proteinGrams = 145, rupees = 150)
        val short = answer(more) as DayAnswer.TooLittleProtein
        val other = short.ways.filterIsInstance<Way.EatMoreKinds>().single()
        assertEquals("Eggs alone are not enough", DietFilter.EVERYTHING, other.diet)
        assertTrue(chicken in other.day.meals.values)
        val everything = answer(wishes.copy(proteinGrams = 200, rupees = 150), DietFilter.EVERYTHING)
        assertTrue((everything as DayAnswer.TooLittleProtein).ways.none { it is Way.EatMoreKinds })
    }

    @Test
    fun `says what the cheapest day costs when nothing fits`() {
        val nothing = answer(wishes.copy(rupees = 60)) as DayAnswer.NothingFits
        assertEquals(8_600, nothing.cheapest.paise)
        assertEquals(
            90,
            nothing.ways
                .filterIsInstance<Way.Spend>()
                .single()
                .rupeesADay,
        )
        assertTrue("Eggs do not make it Rs 60", nothing.ways.none { it is Way.EatMoreKinds })
        val withEggs = answer(wishes.copy(rupees = 80)) as DayAnswer.NothingFits
        assertEquals(
            DietFilter.WITH_EGGS,
            withEggs.ways
                .filterIsInstance<Way.EatMoreKinds>()
                .single()
                .diet,
        )
        val dinners = listOf(thali, dal)
        assertEquals(
            DayAnswer.NoFullDay,
            answerFor(wishes, DietFilter.VEGETARIAN) { MealSearch(dinners, it, priceList()) },
        )
    }

    @Test
    fun `fills only the gaps, and with few repeats`() {
        val planned =
            listOf(PlannedMeal("1", today, Meal.LUNCH, rajmaRice), PlannedMeal("2", tomorrow, Meal.DINNER, dal))
        val week = mealWeek(today, planned, emptyList())
        val new = search().fillWeek(week, Meal.BREAKFAST, priceList()) { wishes }
        assertEquals(26, new.size)
        assertTrue(new.none { it.date == today && it.meal == Meal.LUNCH })
        val all = new + planned.map { NewMeal(it.date, it.meal, it.dish as SetMeal) }
        all.groupBy { it.date }.forEach { (date, day) ->
            assertEquals(4, day.size)
            assertTrue("$date", day.sumOf { checkNotNull(priceList().costOf(it.dish)) } <= 12_000)
            assertTrue(day.count { it.dish.hasSoyaChunks } <= 1)
            assertFalse(day.any { it.dish == dalRice } && day.any { it.dish == dal })
        }
        val breakfasts = all.filter { it.meal == Meal.BREAKFAST }.sortedBy { it.date }.map { it.dish }
        assertTrue("Not twice in a row", breakfasts.zipWithNext().none { (one, next) -> one == next })
    }

    @Test
    fun `today only gets what is still to come, and no beans that had to soak`() {
        val onlyRajma = listOf(chilla, milk, thali, rajmaRice)
        val search = MealSearch(onlyRajma, DietFilter.VEGETARIAN, priceList())
        val week = mealWeek(today, emptyList(), emptyList())
        val new = search.fillWeek(week, Meal.LUNCH, priceList()) { wishes.copy(rupees = 130) }
        assertEquals(
            "Lunch stays empty",
            listOf(Meal.SNACK, Meal.DINNER),
            new.filter { it.date == today }.map { it.meal },
        )
        assertEquals(4, new.count { it.date == tomorrow })
    }

    @Test
    fun `what is eaten counts for the rest of the day`() {
        val eaten =
            FoodEntry(
                id = "1",
                date = today,
                eatenAt = Instant.EPOCH,
                meal = Meal.BREAKFAST,
                name = "Something",
                eaten = Eaten.OfFood(null, 100),
                nutrition = Nutrition(6_000, 20_000),
                paise = 6_000,
            )
        val week = mealWeek(today, emptyList(), listOf(eaten)).take(1)
        val new = search().fillWeek(week, Meal.LUNCH, priceList()) { wishes }
        assertEquals("Rs 60 are left, and three meals cost Rs 59 at least", 3, new.size)
        assertTrue(new.sumOf { checkNotNull(priceList().costOf(it.dish)) } <= 6_000)
        val less = mealWeek(today, emptyList(), listOf(eaten.copy(paise = 8_000))).take(1)
        assertEquals("One stays empty", 2, search().fillWeek(less, Meal.LUNCH, priceList()) { wishes }.size)
    }

    @Test
    fun `the day that the user has seen comes first`() {
        val seen =
            DayOfMeals(
                mapOf(
                    Meal.BREAKFAST to oats,
                    Meal.LUNCH to curdRice,
                    Meal.SNACK to chaat,
                    Meal.DINNER to dal,
                ),
                0,
            )
        val breakfast = PlannedMeal("1", today, Meal.BREAKFAST, chilla)
        val week = mealWeek(today, listOf(breakfast), emptyList())
        val new = search().fillWeek(week, Meal.BREAKFAST, priceList(), seen) { wishes }
        assertEquals(seen.meals.values.toList(), new.filter { it.date == tomorrow }.map { it.dish })
    }

    @Test
    fun `asks for the prices of a full day first`() {
        val needed = pricesToEnter(meals, DietFilter.VEGETARIAN, foods, PriceList(foods, emptyList(), today))
        assertEquals("Each meal has its own food, and two more", 14, needed.foods.size)
        assertEquals(4, needed.missingForADay)
        assertEquals(12, needed.mealsLeftOut)
        val first = needed.missing.take(4).map { food -> prices.first { it.foodId == food.id } }
        val then = PriceList(foods, first, today)
        assertEquals(0, pricesToEnter(meals, DietFilter.VEGETARIAN, foods, then).missingForADay)
        assertTrue(MealSearch(meals, DietFilter.VEGETARIAN, then).cheapestDay() != null)
        val dinners = pricesToEnter(listOf(thali), DietFilter.VEGETARIAN, foods, then)
        assertNull("There is no breakfast", dinners.missingForADay)
    }

    private val tomorrow get() = today.plusDays(1)

    private fun search(diet: DietFilter = DietFilter.VEGETARIAN) = MealSearch(meals, diet, priceList())

    private fun answer(
        wishes: DayWishes,
        diet: DietFilter = DietFilter.VEGETARIAN,
    ) = answerFor(wishes, diet) { search(it) }

    private fun priceList() = PriceList(foods, prices, today)

    /** One serving of a recipe that has the numbers of the meal. */
    private fun meal(
        name: String,
        time: Meal,
        kcal: Int,
        protein: Int,
        rupees: Int,
        diet: Diet = Diet.VEG,
        hasSoya: Boolean = false,
        soaks: Boolean = false,
    ): SetMeal {
        val food = food(name, Nutrition(kcal * 10, protein * 1_000)).copy(diet = diet)
        foods += food
        prices += price(food, rupees)
        val extra = listOfNotNull((soya to 100).takeIf { hasSoya }, (rajma to 100).takeIf { soaks })
        val recipe = recipe(name.substringBefore(','), food to 200, *extra.toTypedArray())
        val soaking =
            recipe.copy(
                ingredients =
                    recipe.ingredients.map {
                        it.copy(soaksOvernight = it.food == rajma)
                    },
                diet = diet,
            )
        return SetMeal(
            name,
            name,
            listOf(time),
            listOf(MealPart.OfRecipe(name, soaking, halfServings = 2)),
            isOwn = false,
        )
    }

    private fun price(
        food: Food,
        rupees: Int,
    ) = FoodPrice(food.id, today, rupees * 100, SaleUnit.WEIGHT, amount = 100, grams = 100)
}
