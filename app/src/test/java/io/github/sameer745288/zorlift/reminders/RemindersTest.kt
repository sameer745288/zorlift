package io.github.sameer745288.zorlift.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.profile.FakeBackupRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class RemindersTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val shown = shadowOf(context.getSystemService(NotificationManager::class.java))
    private val monday = LocalDate.of(2026, 12, 21)
    private val sunday = monday.plusDays(6)
    private var now = monday.atTime(9, 0)
    private val clock =
        object : Clock() {
            override fun instant(): Instant = now.atZone(ZoneId.systemDefault()).toInstant()

            override fun getZone(): ZoneId = ZoneOffset.UTC

            override fun withZone(zone: ZoneId) = error("Not used here")
        }

    private val repository = FakeReminderRepository(ReminderChoices(on = ReminderKind.entries.toSet()))
    private val workouts = FakeWorkoutRepository()
    private val history = FakeHistoryRepository()
    private val body = FakeBodyRepository()
    private val backups = FakeBackupRepository()
    private val push = PlannedRoutine("push", "Push A")
    private val plans =
        FakePlanRepository(
            Plan(
                "plan",
                "Plan",
                monday,
                weeks = null,
                days = mapOf(DayOfWeek.MONDAY to push, DayOfWeek.SUNDAY to push),
            ),
        )
    private val routines =
        object : RoutineRepository {
            override val all = flowOf(emptyList<RoutineSummary>())

            override val withExercises = flowOf(emptyList<Routine>())

            override suspend fun byId(id: String) =
                Routine(
                    id = id,
                    name = "Push A",
                    exercises =
                        listOf("Bench press", "Dips").map {
                            val chest = MuscleGroup.CHEST
                            RoutineExercise(it, it, it, LogType.WEIGHT_REPS, false, true, chest, Targets(sets = 8))
                        },
                )

            override suspend fun save(routine: Routine) = error("Not used here")

            override suspend fun remove(id: String) = error("Not used here")

            override suspend fun reorder(ids: List<String>) = error("Not used here")
        }
    private val reminders =
        Reminders(
            repository,
            plans,
            history,
            workouts,
            body,
            backups,
            clock,
            ReminderAlarm(context),
            ReminderNotifications(context, routines, workouts, FakeSettingsRepository()),
        )

    @Test
    fun `a late alarm still announces the workout, without its weight`() =
        runTest {
            workouts.last = listOf(LoggedSet(SetType.WORKING, weightGrams = 72_500, reps = 8))
            reminders.showDue()
            assertEquals(monday.atTime(17, 45), alarm())
            assertEquals(0, shown.size())

            now = monday.atTime(18, 10)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertTrue(notification.title.orEmpty().startsWith("Push A at 6:30"))
            assertEquals("2 exercises, about 55 minutes. Bench press is first.", notification.text)
            assertEquals("Push A today", notification.publicVersion.title)
            assertEquals("Bench press is first.", notification.publicVersion.text)
            assertEquals(
                listOf("Start now", "In an hour", "Not today"),
                notification.actions.map { it.title.toString() },
            )
            assertEquals("Not twice", sunday, alarm()?.toLocalDate())
            reminders.showDue()
            assertEquals(1, shown.size())
        }

    @Test
    fun `the weight shows when the user wants that`() =
        runTest {
            workouts.last = listOf(LoggedSet(SetType.WORKING, weightGrams = 72_500, reps = 8))
            repository.choices.value = repository.choices.value.copy(hidesNumbers = false)
            now = monday.atTime(18, 40)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("It is past the usual time", "Push A today", notification.title)
            assertEquals("2 exercises, about 55 minutes. Bench press is first, at 72.5 kg.", notification.text)
            assertNull(notification.publicVersion)
        }

    @Test
    fun `in an hour comes once more, and not today stops it`() =
        runTest {
            now = monday.atTime(17, 45)
            reminders.showDue()
            now = monday.atTime(17, 50)
            reminders.askAgain()
            assertEquals(0, shown.size())
            assertEquals(monday.atTime(18, 50), alarm())

            now = monday.atTime(18, 55)
            reminders.showDue()
            val second = shown.allNotifications.single()
            assertEquals(listOf("Start now", "Not today"), second.actions.map { it.title.toString() })

            reminders.notToday()
            assertEquals(0, shown.size())
            assertEquals(sunday, alarm()?.toLocalDate())
            assertTrue("The workout stays in the plan", checkNotNull(plans.plan).changes.isEmpty())
        }

    @Test
    fun `a reminder goes when its reason is gone`() =
        runTest {
            now = sunday.atTime(8, 5)
            reminders.showDue()
            assertEquals("Weigh-in day", shown.allNotifications.single().title)

            backgroundScope.launch { reminders.keepUpToDate() }
            runCurrent()
            assertEquals(1, shown.size())
            body.save(BodyEntry(MeasurementKind.WEIGHT, 71_400, sunday))
            runCurrent()
            assertEquals(0, shown.size())
        }

    @Test
    fun `nothing pops up while the app is open, and the alarm follows the plan`() =
        runTest {
            now = monday.atTime(17, 50)
            backgroundScope.launch { reminders.keepUpToDate() }
            runCurrent()
            assertEquals(0, shown.size())
            assertEquals("A little later", monday.atTime(18, 20), alarm())

            repository.change(repository.choices.value.copy(workoutTime = LocalTime.of(20, 0)))
            runCurrent()
            assertEquals(monday.atTime(19, 15), alarm())

            workouts.start("push")
            runCurrent()
            assertEquals(sunday.atTime(8, 0), alarm())

            repository.change(ReminderChoices())
            runCurrent()
            assertNull(alarm())
        }

    @Test
    fun `a full phone shows nothing instead of the same again and again`() =
        runTest {
            repository.isFull = true
            now = monday.atTime(17, 45)
            reminders.showDue()
            assertEquals(0, shown.size())
            assertNull(alarm())
        }

    @Test
    fun `a backup says when the last one was`() =
        runTest {
            backups.lastBackup.value = Instant.parse("2026-11-20T12:00:00Z")
            now = monday.plusDays(1).atTime(12, 0)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("Time for a backup", notification.title)
            assertTrue(notification.text.orEmpty().contains("20"))
            assertFalse(
                notification.publicVersion.text
                    .orEmpty()
                    .contains("20"),
            )
        }

    @Test
    fun `the look back counts the week, and keeps the numbers off the lock screen`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.LOOK_BACK))
            history.workouts.value =
                listOf(sunday.minusDays(1) to 16, monday to 12, monday.minusDays(1) to 20).map { (day, sets) ->
                    FinishedWorkout("$day", "Push A", day, minutes = 50, sets = sets)
                }
            now = sunday.atTime(19, 20)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("2 workouts this week", notification.title)
            assertEquals("28 sets in all. See what your numbers are saying.", notification.text)
            assertEquals("A look back on your week", notification.publicVersion.title)
            assertEquals(listOf("Open Insights"), notification.actions.map { it.title.toString() })
            reminders.showDue()
            assertEquals("Not twice", 1, shown.size())
        }

    private fun alarm(): LocalDateTime? =
        alarms.scheduledAlarms.singleOrNull()?.let {
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.triggerAtMs), ZoneId.systemDefault())
        }

    private val Notification.title get() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
}
