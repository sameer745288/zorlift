package io.github.sameer745288.zorlift.domain.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FoodWeekTest {
    /** A Saturday. */
    private val today = LocalDate.parse("2026-12-26")
    private val targets = listOf(DatedTargets(today.minusDays(30), DailyTargets(kcal = 2_400, proteinGrams = 100)))

    @Test
    fun `the week ends yesterday and leaves out days without food`() {
        val week = week(ate(0, kcal = 900), ate(1, kcal = 2_000), ate(1, kcal = 400), ate(7, kcal = 2_000), ate(8))
        assertEquals(today.minusDays(7) to today.minusDays(1), week.days.first().date to week.days.last().date)
        assertEquals(5, week.daysWithout)
        assertEquals("Of two days", 22_000, week.kcalTenths)
        assertEquals(2_400, week.targets?.kcal)
        assertNull("Too few days to say anything", week.protein)
    }

    @Test
    fun `a week without food has no average`() {
        val week = week()
        assertEquals(7, week.daysWithout)
        assertEquals(listOf(null, null), listOf(week.kcalTenths, week.proteinMilligrams))
    }

    @Test
    fun `95 percent of the protein is enough, and each day has its own target`() {
        val changed = targets + DatedTargets(today.minusDays(2), DailyTargets(proteinGrams = 150))
        val week =
            week(
                ate(1, protein = 142),
                ate(2, protein = 143),
                ate(3, protein = 95),
                ate(4, protein = 94),
                targets = changed,
            )
        assertEquals(listOf(null, null, null, false, true, true, false), week.days.map { it.hitProtein })
        assertNull("No target", week(ate(1, protein = 100), targets = emptyList()).days.last().hitProtein)
    }

    @Test
    fun `nobody is told that a day was short when a food has no protein value`() {
        val unknown = ate(1).copy(nutrition = Nutrition(kcalTenths = 1_000))
        assertNull(week(unknown, ate(1, protein = 60)).days.last().hitProtein)
        assertNull(week(unknown).days.last().hitProtein)
        assertEquals(true, week(unknown, ate(1, protein = 100)).days.last().hitProtein)
    }

    @Test
    fun `says which days were short and by how much`() {
        val eaten = arrayOf(ate(6, protein = 72), ate(4, protein = 65), ate(3, protein = 100), ate(1, protein = 98))
        val days = listOf(today.minusDays(6), today.minusDays(4))
        assertEquals(ProteinNews.Short(days, grams = 30, onlyOnRestDays = false), week(*eaten).protein)
        assertEquals(
            ProteinNews.Short(days, grams = 30, onlyOnRestDays = true),
            week(*eaten, workouts = setOf(today.minusDays(3))).protein,
        )
        assertEquals(
            "Not when a workout day was short too",
            ProteinNews.Short(days, grams = 30, onlyOnRestDays = false),
            week(*eaten, workouts = setOf(today.minusDays(3), today.minusDays(4))).protein,
        )
        val enough = arrayOf(ate(1, protein = 100), ate(2, protein = 120), ate(5, protein = 95))
        assertEquals(ProteinNews.Reached(days = 3), week(*enough).protein)
        val unknown = ate(3).copy(nutrition = Nutrition(kcalTenths = 1_000))
        assertNull("Nobody knows about one of them", week(*enough, unknown).protein)
    }

    @Test
    fun `spending counts the days with food and a budget`() {
        val budgets =
            listOf(
                DatedBudget(today.minusDays(5), FoodBudget(rupeesAMonth = 3_600)),
                DatedBudget(today.minusDays(2), FoodBudget(rupeesAMonth = 3_000)),
            )
        val before = ate(6).copy(paise = 9_000)
        val eaten = listOf(before, ate(5).copy(paise = 8_050), ate(2).copy(paise = 4_000), ate(0).copy(paise = 1_000))
        assertEquals(
            FoodSpending(CostTotal(paise = 12_050, withoutPrice = 0), limitRupees = 220, days = 2),
            foodSpending(today, eaten, budgets),
        )
        assertEquals(
            "It says what it had to leave out",
            FoodSpending(CostTotal(paise = 12_050, withoutPrice = 1), limitRupees = 340, days = 3),
            foodSpending(today, eaten + ate(4), budgets),
        )
        assertNull("Nobody knows", foodSpending(today, listOf(ate(4)), budgets))
        assertNull("Without a budget", foodSpending(today, eaten, emptyList()))
        assertNull("Without a limit", foodSpending(today, eaten, listOf(DatedBudget(today.minusDays(9), FoodBudget()))))
        assertNull("Nothing was logged", foodSpending(today, listOf(before), budgets))
    }

    private fun week(
        vararg entries: FoodEntry,
        targets: List<DatedTargets> = this.targets,
        workouts: Set<LocalDate> = emptySet(),
    ) = foodWeek(today, entries.toList(), targets, workouts)

    private fun ate(
        daysAgo: Long,
        kcal: Int = 500,
        protein: Int = 20,
    ) = FoodEntry(
        id = "$daysAgo $kcal $protein",
        date = today.minusDays(daysAgo),
        eatenAt = Instant.EPOCH,
        meal = Meal.LUNCH,
        name = "Rice",
        eaten = Eaten.OfFood(variantId = null, grams = 100),
        nutrition = Nutrition(kcalTenths = kcal * 10, proteinMilligrams = protein * 1_000),
    )
}
