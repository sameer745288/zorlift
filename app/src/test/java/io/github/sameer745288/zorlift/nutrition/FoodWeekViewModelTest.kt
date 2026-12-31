package io.github.sameer745288.zorlift.nutrition

import io.github.sameer745288.zorlift.budget.FakeBudgetRepository
import io.github.sameer745288.zorlift.domain.food.CostTotal
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import io.github.sameer745288.zorlift.domain.food.FoodSpending
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.ProteinNews
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class FoodWeekViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val now = LocalDateTime.of(2026, 12, 30, 20, 0)
    private val today = now.toLocalDate()
    private val milk = Rice.copy(id = "cow-milk", variants = Rice.variants.takeLast(1))
    private val dal = Roti.copy(id = "dal")
    private val budgets = FakeBudgetRepository(today.minusDays(3), FoodBudget(rupeesAMonth = 3_600))

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `puts food, targets and workouts of the last seven full days together`() =
        runTest(dispatcher) {
            // 24 g of protein on workout days, 8 g on the others.
            val state =
                open(FakeFoodRepository(milk, dal), ate(0, 900), ate(1, 100), ate(2, 300), ate(4, 100), ate(8, 900))
            assertEquals(listOf(null, null, null, false, null, true, false), state?.week?.days?.map { it.hitProtein })
            assertEquals("Not today", 5_000, state?.week?.kcalTenths)
            assertEquals(
                ProteinNews.Short(listOf(today.minusDays(4), today.minusDays(1)), grams = 10, onlyOnRestDays = true),
                state?.week?.protein,
            )
            assertEquals("100 g of the one, 40 g of the other", 2_690 + 3_200, state?.milkAndDalMilligrams)
        }

    @Test
    fun `says what the food cost since there is a budget`() =
        runTest(dispatcher) {
            val eaten = listOf(4L, 2L, 1L, 0L).map { ate(it, 100).copy(paise = 7_500) }
            val state = open(FakeFoodRepository(milk), *eaten.toTypedArray())
            assertEquals(FoodSpending(CostTotal(15_000, 0), limitRupees = 240, days = 2), state?.spending)
            assertNull(open(FakeFoodRepository(milk), ate(1, 100))?.spending)
        }

    @Test
    fun `gives no tip without the foods for it`() =
        runTest(dispatcher) {
            assertNull(checkNotNull(open(FakeFoodRepository(milk), ate(1, 100))).milkAndDalMilligrams)
        }

    private fun TestScope.open(
        foods: FakeFoodRepository,
        vararg entries: FoodEntry,
    ): FoodWeekState? {
        val targets = FakeTargetRepository(today)
        targets.all.value = listOf(DatedTargets(today.minusDays(30), DailyTargets(proteinGrams = 20)))
        val workout =
            FinishedWorkout(id = "1", routineName = "Push", date = today.minusDays(2), minutes = 40, sets = 12)
        val clock = Clock.fixed(now.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
        val viewModel =
            FoodWeekViewModel(
                diary = FakeFoodDiaryRepository(*entries),
                targets = targets,
                history = FakeHistoryRepository(listOf(workout)),
                foods = foods,
                budgets = budgets,
                clock = clock,
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel.state.value
    }

    private fun ate(
        daysAgo: Long,
        grams: Int,
    ) = eaten("$daysAgo", now.minusDays(daysAgo), Meal.DINNER, Roti, grams)
}
