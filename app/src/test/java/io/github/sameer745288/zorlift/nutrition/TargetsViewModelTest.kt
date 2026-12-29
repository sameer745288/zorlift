package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.SavedStateHandle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.food.Age
import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Formula
import io.github.sameer745288.zorlift.domain.food.UsualDay
import io.github.sameer745288.zorlift.domain.food.on
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TargetsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate.of(2026, 12, 29)
    private val clock =
        Clock.fixed(today.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())
    private val targets = FakeTargetRepository(today)
    private val settings = FakeSettingsRepository()
    private val body = FakeBodyRepository()
    private val plans = FakePlanRepository()
    private val saved = SavedStateHandle()

    private val answers =
        BodyAnswers(
            heightMillimetres = 1_750,
            age = Age(25, on = today),
            formula = Formula.MAN,
            day = UsualDay.SITTING,
            workoutsAWeek = 4,
        )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `asks one thing after another and never fills in an answer`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertEquals(BodyAnswers(workoutsAWeek = 0), viewModel.now.draft.answers)
            assertMissing(R.string.targets_needs_weight, viewModel)
            viewModel.typeWeight(71_400)
            assertMissing(R.string.targets_needs_height, viewModel)
            viewModel.typeHeight(58)
            assertMissing(R.string.targets_check_height, viewModel)
            viewModel.typeHeight(1_750)
            assertMissing(R.string.targets_needs_age, viewModel)
            viewModel.typeAge(25)
            assertMissing(R.string.targets_needs_formula, viewModel)
            viewModel.choose(Formula.MAN)
            assertMissing(R.string.targets_needs_day, viewModel)
            viewModel.choose(UsualDay.SITTING)
            repeat(4) { viewModel.changeWorkouts(+1) }
            assertMissing(null, viewModel)

            viewModel.workOut()
            runCurrent()
            assertEquals(TargetsPage.RESULT, viewModel.now.draft.page)
            assertEquals(2_500, viewModel.now.targets.kcal)
        }

    @Test
    fun `knows the weight, the plan and the answers of the last time`() =
        runTest(dispatcher) {
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_000, today.minusDays(2)))
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_800, today))
            settings.bodyAnswers.value = answers.copy(workoutsAWeek = 1)
            val push = PlannedRoutine("push", "Push A")
            val days = listOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY).associateWith { push }
            plans.plan = Plan("plan", "Push", today.minusDays(7), weeks = null, days = days)
            val draft = open().now.draft
            assertEquals(71_400, draft.weightGrams)
            assertEquals(WeightFrom.AVERAGE, draft.weightFrom)
            assertEquals(answers.copy(workoutsAWeek = 2), draft.answers)
            assertTrue(draft.hasWorkoutsOfPlan)
        }

    @Test
    fun `the numbers follow the goal until they are changed for it, and are saved with the answers`() =
        runTest(dispatcher) {
            val viewModel = openWithAnswers()
            viewModel.workOut()
            settings.aim.value = Aim(Goal.BUILD_MUSCLE)
            runCurrent()
            assertEquals(DailyTargets(2_750, 115, 75, 2_000), viewModel.now.targets)
            viewModel.stepKcal(up = false)
            viewModel.stepProtein(up = true)
            viewModel.stepWater(up = true)
            runCurrent()
            assertEquals(DailyTargets(2_700, 120, 75, 2_250), viewModel.now.targets)

            targets.canSave = false
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.saveFailed)
            targets.canSave = true
            viewModel.save()
            runCurrent()
            assertTrue(viewModel.now.isDone)
            assertEquals(DailyTargets(2_700, 120, 75, 2_250), targets.all.value.on(today))
            assertEquals(answers, settings.bodyAnswers.value)
            assertTrue("A typed weight is no weigh-in", body.entries.value.isEmpty())
        }

    @Test
    fun `another goal starts from its own numbers`() =
        runTest(dispatcher) {
            val viewModel = openWithAnswers()
            viewModel.workOut()
            runCurrent()
            viewModel.stepKcal(up = true)
            runCurrent()
            assertEquals(2_550, viewModel.now.targets.kcal)
            settings.aim.value = Aim(Goal.LOSE_FAT)
            runCurrent()
            assertEquals(2_100, viewModel.now.targets.kcal)
        }

    @Test
    fun `nobody goes under the lowest, also not with own numbers`() =
        runTest(dispatcher) {
            val viewModel = openWithAnswers()
            viewModel.workOut()
            repeat(40) {
                viewModel.stepKcal(up = false)
                runCurrent()
            }
            assertEquals(1_500, viewModel.now.targets.kcal)

            viewModel.back()
            runCurrent()
            viewModel.typeOwn()
            runCurrent()
            assertMissing(R.string.targets_needs_number, viewModel)
            viewModel.changeOwn { it.copy(kcal = 1_400) }
            assertMissing(R.string.targets_check_numbers, viewModel)
            assertTrue(viewModel.now.isTooLow)
            viewModel.changeOwn { it.copy(kcal = 1_830, proteinGrams = 130, fatGrams = 200) }
            assertMissing(R.string.targets_check_numbers, viewModel)
            viewModel.changeOwn { it.copy(fatGrams = null) }
            assertMissing(null, viewModel)
            viewModel.save()
            runCurrent()
            assertEquals(DailyTargets(kcal = 1_830, proteinGrams = 130), targets.all.value.on(today))
        }

    @Test
    fun `there are no numbers under 18, and old ones go`() =
        runTest(dispatcher) {
            targets.change(DailyTargets(kcal = 2_000))
            val viewModel = open()
            viewModel.typeOwn()
            runCurrent()
            assertEquals("Not without the age", TargetsPage.QUESTIONS, viewModel.now.draft.page)
            viewModel.typeAge(17)
            runCurrent()
            viewModel.typeOwn()
            runCurrent()
            assertEquals(TargetsPage.TOO_YOUNG, viewModel.now.draft.page)
            viewModel.goWithoutTargets()
            runCurrent()
            assertTrue(viewModel.now.isDone)
            assertNull(targets.all.value.on(today))
            assertEquals(Age(17, on = today), settings.bodyAnswers.value.age)
        }

    @Test
    fun `the page survives Android closing the app, and Back goes to the questions first`() =
        runTest(dispatcher) {
            openWithAnswers().workOut()
            val reopened = open()
            assertEquals(TargetsPage.RESULT, reopened.now.draft.page)
            assertTrue(reopened.back())
            runCurrent()
            assertEquals(answers, reopened.now.draft.answers)
            assertFalse(reopened.back())
        }

    private val TargetsViewModel.now get() = checkNotNull(state.value)

    private fun TestScope.assertMissing(
        text: Int?,
        viewModel: TargetsViewModel,
    ) {
        runCurrent()
        assertEquals(text, viewModel.now.missing)
    }

    private fun TestScope.openWithAnswers(): TargetsViewModel {
        settings.bodyAnswers.value = answers
        return open().also {
            it.typeWeight(71_400)
            runCurrent()
        }
    }

    private fun TestScope.open() =
        TargetsViewModel(targets, settings, body, plans, clock, saved).also {
            backgroundScope.launch { it.state.collect {} }
            runCurrent()
        }
}
