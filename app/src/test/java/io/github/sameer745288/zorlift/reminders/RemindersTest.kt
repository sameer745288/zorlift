package io.github.sameer745288.zorlift.reminders

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.sameer745288.zorlift.body.FakeBodyRepository
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.MealPart
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.RoutineRepository
import io.github.sameer745288.zorlift.domain.training.RoutineSummary
import io.github.sameer745288.zorlift.domain.training.Targets
import io.github.sameer745288.zorlift.history.FakeHistoryRepository
import io.github.sameer745288.zorlift.meals.FakeMealPlanRepository
import io.github.sameer745288.zorlift.meals.Rajma
import io.github.sameer745288.zorlift.meals.RajmaMeal
import io.github.sameer745288.zorlift.meals.TwoRoti
import io.github.sameer745288.zorlift.nutrition.FakeFoodDiaryRepository
import io.github.sameer745288.zorlift.nutrition.FakeTargetRepository
import io.github.sameer745288.zorlift.nutrition.FakeWaterRepository
import io.github.sameer745288.zorlift.nutrition.GLASS
import io.github.sameer745288.zorlift.nutrition.Rice
import io.github.sameer745288.zorlift.nutrition.drink
import io.github.sameer745288.zorlift.nutrition.eaten
import io.github.sameer745288.zorlift.planner.FakePlanRepository
import io.github.sameer745288.zorlift.profile.FakeBackupRepository
import io.github.sameer745288.zorlift.profile.FakeSettingsRepository
import io.github.sameer745288.zorlift.workout.FakeNextStepRepository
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

    private val repository =
        FakeReminderRepository(ReminderChoices(on = ReminderKind.entries.filter { it.comesWithYes }.toSet()))
    private val workouts = FakeWorkoutRepository()
    private val nextSteps = FakeNextStepRepository()
    private val history = FakeHistoryRepository()
    private val body = FakeBodyRepository()
    private val backups = FakeBackupRepository()
    private val diary = FakeFoodDiaryRepository()
    private val plannedMeals = FakeMealPlanRepository(diary)
    private val water = FakeWaterRepository()
    private val targets = FakeTargetRepository(monday, DailyTargets(waterMillilitres = 2_000))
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
            diary,
            plannedMeals,
            water,
            targets,
            clock,
            ReminderAlarm(context),
            ReminderNotifications(context, routines, nextSteps, FakeSettingsRepository()),
        )

    @Test
    fun `a late alarm still announces the workout, without its weight`() =
        runTest {
            nextSteps.startWeight = 72_500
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
            nextSteps.startWeight = 72_500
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
            reminders.askAgain(ReminderKind.WORKOUT)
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

    @Test
    fun `the evening before says what has to soak, and once more in an hour`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.SOAK))
            plannedMeals.plan(monday.plusDays(1), Meal.LUNCH, RajmaMeal)
            reminders.showDue()
            assertEquals(monday.atTime(20, 0), alarm())
            now = monday.atTime(20, 10)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("Soak the rajma tonight", notification.title)
            assertEquals("60 g in plenty of water, for tomorrow’s rajma curry.", notification.text)
            assertEquals("Soak the rajma tonight", notification.publicVersion.title)
            assertNull("Numbers are hidden", notification.publicVersion.text)
            assertEquals(listOf("Done", "In an hour"), notification.actions.map { it.title.toString() })
            assertEquals(
                listOf(ReminderReceiver.SOAKED, ReminderReceiver.SOAK_IN_AN_HOUR),
                notification.actions.map { shadowOf(it.actionIntent).savedIntent.action },
            )

            reminders.askAgain(ReminderKind.SOAK)
            assertEquals(0, shown.size())
            assertEquals(monday.atTime(21, 10), alarm())
            now = monday.atTime(21, 15)
            reminders.showDue()
            assertEquals(
                listOf("Done"),
                shown.allNotifications
                    .single()
                    .actions
                    .map { it.title.toString() },
            )
            reminders.soaked()
            reminders.showDue()
            assertEquals(0, shown.size())
            assertNull(alarm())
        }

    @Test
    fun `what soaks for two recipes is said in one go`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.SOAK))
            val tomorrow = monday.plusDays(1)
            plannedMeals.plan(tomorrow, Meal.LUNCH, RajmaMeal)
            plannedMeals.plan(tomorrow, Meal.DINNER, RajmaMeal)
            now = monday.atTime(20, 10)
            reminders.showDue()
            assertEquals(
                "120 g in plenty of water, for tomorrow’s rajma curry.",
                shown.allNotifications.single().text,
            )
            val part = RajmaMeal.parts.single() as MealPart.OfRecipe
            val chana =
                part.recipe.run {
                    val chana = Rajma.copy(id = "chana", name = "Kala chana")
                    copy(id = "chana-curry", ingredients = ingredients.map { it.copy(food = chana, grams = 100) })
                }
            plannedMeals.plan(tomorrow, Meal.DINNER, SingleRecipe(chana))
            repository.memory.value = ReminderMemory()
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("Soak the rajma and kala chana tonight", notification.title)
            assertEquals(
                "60 g rajma and 50 g kala chana in plenty of water, for tomorrow.",
                notification.text,
            )
        }

    @Test
    fun `dinner is asked about until it is logged`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.DINNER))
            diary.entries.value = listOf(eaten("1", monday.atTime(13, 0), Meal.LUNCH, Rice, grams = 200))
            now = monday.atTime(21, 40)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("Did you have dinner?", notification.title)
            assertEquals("Nothing is logged for it yet.", notification.text)
            assertEquals(listOf("Add dinner"), notification.actions.map { it.title.toString() })
            assertEquals(
                Arrival.ADD_DINNER.name,
                shadowOf(notification.actions.single().actionIntent).savedIntent.action,
            )

            diary.entries.value += eaten("2", now, Meal.DINNER, Rice, grams = 200)
            reminders.showDue()
            assertEquals(0, shown.size())
        }

    @Test
    fun `a planned dinner is asked about by its name`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.DINNER))
            val dish = TwoRoti.copy(name = "Paneer, 2 roti, dal")
            plannedMeals.plan(monday, Meal.DINNER, dish)
            now = monday.atTime(21, 40)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("You planned paneer, 2 roti, dal.", notification.text)
            assertEquals("Nothing is logged for it yet.", notification.publicVersion.text)
            assertEquals(listOf("Ate as planned", "Something else"), notification.actions.map { it.title.toString() })
            assertEquals(
                listOf(Arrival.EAT_DINNER.name, Arrival.ADD_DINNER.name),
                notification.actions.map { shadowOf(it.actionIntent).savedIntent.action },
            )

            plannedMeals.plan(monday, Meal.DINNER, dish.copy(name = "Mum’s dinner", isOwn = true))
            repository.memory.value = ReminderMemory()
            reminders.showDue()
            assertEquals("You planned Mum’s dinner.", shown.allNotifications.single().text)
        }

    @Test
    fun `a glass can be added from the reminder about water`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.WATER))
            water.drink(GLASS, clock)
            now = monday.atTime(16, 5)
            reminders.showDue()
            val notification = shown.allNotifications.single()
            assertEquals("Time for some water?", notification.title)
            assertEquals("You are not halfway to today’s goal yet.", notification.text)
            val button = notification.actions.single()
            assertEquals("Add a glass", button.title.toString())
            assertEquals(ReminderReceiver.ADD_GLASS, shadowOf(button.actionIntent).savedIntent.action)
            val flags = shadowOf(button.actionIntent).flags
            assertTrue("A double tap is one glass", flags and PendingIntent.FLAG_ONE_SHOT != 0)

            water.canSave = false
            reminders.addGlass()
            assertEquals("Nothing was saved", 1, shown.size())
            water.canSave = true
            reminders.addGlass()
            assertEquals(0, shown.size())
            assertEquals(listOf(250, 250), water.drinks.value.map { it.millilitres })
            reminders.showDue()
            assertEquals("Once a day, also when it is still less than half", 0, shown.size())
        }

    @Test
    fun `the water says its numbers only when they are not hidden`() =
        runTest {
            repository.choices.value = ReminderChoices(on = setOf(ReminderKind.WATER), hidesNumbers = false)
            repeat(2) { water.drink(GLASS, clock) }
            now = monday.atTime(16, 5)
            reminders.showDue()
            assertEquals("0.5 L of 2 L so far.", shown.allNotifications.single().text)
        }

    private fun alarm(): LocalDateTime? =
        alarms.scheduledAlarms.singleOrNull()?.let {
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.triggerAtMs), ZoneId.systemDefault())
        }

    private val Notification.title get() = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
}
