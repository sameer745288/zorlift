package io.github.sameer745288.zorlift.reminders

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.workout.RestNotifications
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RemindersViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val phone = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val repository = FakeReminderRepository()
    private val targets = FakeTargetRepository(LocalDate.of(2026, 12, 1))
    private val notifications = notificationsWithoutRoutines()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a blocked reminder keeps its choice until the phone lets it through`() =
        runTest(dispatcher) {
            phone.setNotificationsEnabled(false)
            val viewModel = open()
            assertFalse("Nothing is wanted yet", viewModel.now().isBlocked)

            viewModel.turn(ReminderKind.WORKOUT, isOn = true)
            runCurrent()
            assertTrue(viewModel.now().isBlocked)
            assertEquals(setOf(ReminderKind.WORKOUT), repository.choices.value.on)

            phone.setNotificationsEnabled(true)
            viewModel.lookAgain()
            runCurrent()
            assertFalse(viewModel.now().isBlocked)
        }

    @Test
    fun `the rest timer is on when the phone lets it, until the user decides`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertTrue(viewModel.now().showsRestTimer)
            phone.setNotificationsEnabled(false)
            viewModel.lookAgain()
            runCurrent()
            assertFalse(viewModel.now().showsRestTimer)
            assertFalse("Nobody asked for it", viewModel.now().isBlocked)

            viewModel.turnRestTimer(isOn = true)
            runCurrent()
            assertTrue(viewModel.now().isBlocked)
            viewModel.turnRestTimer(isOn = false)
            runCurrent()
            assertFalse(viewModel.now().isBlocked)
            phone.setNotificationsEnabled(true)
            viewModel.lookAgain()
            runCurrent()
            assertFalse(viewModel.now().showsRestTimer)
        }

    @Test
    fun `each switch is kept on its own, and a failure is said`() =
        runTest(dispatcher) {
            val viewModel = open()
            viewModel.turn(ReminderKind.WORKOUT, isOn = true)
            viewModel.turn(ReminderKind.BACKUP, isOn = true)
            viewModel.turn(ReminderKind.WORKOUT, isOn = false)
            viewModel.hideNumbers(false)
            viewModel.changeWorkoutTime(LocalTime.of(7, 0))
            runCurrent()
            assertEquals(setOf(ReminderKind.BACKUP), viewModel.now().choices.on)
            assertFalse(viewModel.now().choices.hidesNumbers)
            assertEquals(LocalTime.of(7, 0), viewModel.now().choices.workoutTime)

            repository.isFull = true
            viewModel.turn(ReminderKind.BACKUP, isOn = false)
            runCurrent()
            assertTrue(viewModel.now().saveFailed)
            assertEquals(setOf(ReminderKind.BACKUP), viewModel.now().choices.on)
        }

    @Test
    fun `yes turns on all but dinner and water, and not now nothing`() =
        runTest(dispatcher) {
            val no = AskAboutRemindersViewModel(repository, notifications)
            no.answer(isYes = false)
            runCurrent()
            assertEquals(false, no.answer.value)
            assertTrue(repository.hasAsked.value)
            assertTrue(
                repository.choices.value.on
                    .isEmpty(),
            )

            val yes = AskAboutRemindersViewModel(repository, notifications)
            yes.answer(isYes = true)
            runCurrent()
            assertEquals(true, yes.answer.value)
            assertEquals(
                ReminderKind.entries.toSet() - ReminderKind.DINNER - ReminderKind.WATER,
                repository.choices.value.on,
            )
        }

    @Test
    fun `the page knows whether there is a water goal`() =
        runTest(dispatcher) {
            val viewModel = open()
            assertFalse(viewModel.now().hasWaterGoal)
            targets.change(DailyTargets(waterMillilitres = 2_000))
            runCurrent()
            assertTrue(viewModel.now().hasWaterGoal)
        }

    private fun TestScope.open(): RemindersViewModel {
        val viewModel =
            RemindersViewModel(
                repository,
                FakePlanRepository(),
                targets,
                notifications,
                RestNotifications(context),
                Clock.systemUTC(),
            )
        backgroundScope.launch { viewModel.state.collect {} }
        runCurrent()
        return viewModel
    }

    private fun RemindersViewModel.now() = checkNotNull(state.value)
}
