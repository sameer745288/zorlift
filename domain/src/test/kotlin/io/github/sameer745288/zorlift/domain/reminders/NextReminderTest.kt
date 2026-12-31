package io.github.sameer745288.zorlift.domain.reminders

import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.domain.food.Nutrition
import io.github.sameer745288.zorlift.domain.food.PlannedMeal
import io.github.sameer745288.zorlift.domain.food.SingleRecipe
import io.github.sameer745288.zorlift.domain.food.food
import io.github.sameer745288.zorlift.domain.food.recipe
import io.github.sameer745288.zorlift.domain.planning.Plan
import io.github.sameer745288.zorlift.domain.planning.PlanChange
import io.github.sameer745288.zorlift.domain.planning.PlannedRoutine
import io.github.sameer745288.zorlift.domain.planning.Schedule
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NextReminderTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val sunday = monday.plusDays(6)
    private val push = PlannedRoutine("push", "Push A")
    private val plan =
        Plan("plan", "Plan", monday, weeks = null, days = mapOf(DayOfWeek.MONDAY to push, DayOfWeek.SUNDAY to push))
    private val facts =
        ReminderFacts(
            choices = ReminderChoices(on = ReminderKind.entries.filter { it.comesWithYes }.toSet()),
            memory = ReminderMemory(),
            schedule = Schedule(listOf(plan)),
            workouts = emptyList(),
            isTraining = false,
            lastWeighIn = null,
            lastBackup = null,
            dinners = emptySet(),
            water = emptyMap(),
            targets = emptyList(),
            planned = emptyList(),
        )

    @Test
    fun `a workout is announced 45 minutes before the usual time`() {
        val next = checkNotNull(facts.next(monday.at(9)))
        assertEquals(ReminderKind.WORKOUT to monday.at(17, 45), next.kind to next.from)
        assertEquals(push, next.routine)

        assertEquals("An hour late is still fine", next, facts.next(monday.at(18, 45)))
        assertEquals("Later it is not", sunday, facts.next(monday.at(18, 46))?.from?.toLocalDate())
    }

    @Test
    fun `nothing comes before the user said yes`() {
        assertNull(facts.copy(choices = ReminderChoices()).next(monday.at(9)))
    }

    @Test
    fun `there is no reminder in the quiet hours`() {
        assertEquals(LocalTime.of(7, 0), workoutReminderTime(LocalTime.of(7, 45)))
        assertNull(workoutReminderTime(LocalTime.of(7, 44)))
        assertEquals(LocalTime.of(21, 59), workoutReminderTime(LocalTime.of(22, 44)))
        assertNull(workoutReminderTime(LocalTime.of(22, 45)))
        assertNull("The evening before is not the day of the workout", workoutReminderTime(LocalTime.of(0, 15)))

        val early = facts.only(ReminderKind.WORKOUT, LocalTime.of(6, 0))
        assertNull(early.next(monday.at(1)))
        val late = checkNotNull(facts.only(ReminderKind.WORKOUT, LocalTime.of(22, 30)).next(monday.at(9)))
        assertEquals(monday.at(21, 45) to monday.at(22), late.from to late.until)
    }

    @Test
    fun `a workout that is done, open, let go or not wanted today is not announced`() {
        val only = facts.only(ReminderKind.WORKOUT)
        val now = monday.at(17, 50)
        val done = FinishedWorkout("1", "Push A", monday, minutes = 50, sets = 12, routineId = "push")
        val letGo = plan.copy(changes = listOf(PlanChange(monday, newDate = null)))
        listOf(
            only.copy(workouts = listOf(done)),
            only.copy(workouts = listOf(done.copy(routineId = null))),
            only.copy(isTraining = true),
            only.copy(schedule = Schedule(listOf(letGo))),
            only.copy(memory = ReminderMemory(notToday = monday)),
        ).forEach {
            assertEquals(sunday.at(17, 45), it.next(now)?.from)
            assertFalse(it.stillApplies(ReminderKind.WORKOUT, monday))
        }
        assertTrue(only.stillApplies(ReminderKind.WORKOUT, monday))
    }

    @Test
    fun `a moved workout is announced on its new day, and a missed one never`() {
        val moved = plan.copy(changes = listOf(PlanChange(monday, newDate = monday.plusDays(2))))
        val only = facts.only(ReminderKind.WORKOUT)
        assertEquals(
            monday.plusDays(2).at(17, 45),
            only.copy(schedule = Schedule(listOf(moved))).next(monday.at(9))?.from,
        )
        assertEquals(sunday.at(17, 45), only.next(monday.plusDays(1).at(9))?.from)
    }

    @Test
    fun `a plan that starts far away is not forgotten`() {
        val start = monday.plusWeeks(20)
        val later = facts.only(ReminderKind.WORKOUT).copy(schedule = Schedule(listOf(plan.copy(startDate = start))))
        assertEquals(start.at(17, 45), later.next(monday.at(9))?.from)
    }

    @Test
    fun `in an hour comes once more, also as the third one of the day`() {
        val shown = ReminderMemory(lastShown = mapOf(ReminderKind.WORKOUT to sunday, ReminderKind.BACKUP to sunday))
        val now = sunday.at(17, 50)
        assertEquals(
            monday.plusWeeks(1),
            facts
                .copy(memory = shown)
                .next(now)
                ?.from
                ?.toLocalDate(),
        )

        val again =
            facts.copy(
                memory = shown.copy(againAt = mapOf(ReminderKind.WORKOUT to checkNotNull(againFrom(now)))),
            )
        val next = checkNotNull(again.next(now))
        assertTrue(next.isSecond)
        assertEquals(sunday.at(18, 50), next.from)
        assertFalse(checkNotNull(again.copy(isTraining = true).next(now)).isSecond)
        assertNull("Quiet by then", againFrom(sunday.at(21)))
    }

    @Test
    fun `two a day at most, and the most important ones`() {
        val old = facts.copy(lastBackup = sunday.minusMonths(1))
        val first = checkNotNull(old.next(sunday.at(6)))
        assertEquals("No weigh-in on this day", ReminderKind.BACKUP to sunday.at(12), first.kind to first.from)

        val made = old.copy(lastBackup = sunday)
        assertEquals(ReminderKind.WEIGH_IN to sunday.at(8), made.next(sunday.at(6))?.let { it.kind to it.from })
        val both = ReminderMemory(lastShown = mapOf(ReminderKind.BACKUP to sunday, ReminderKind.WEIGH_IN to sunday))
        assertEquals(
            monday.plusWeeks(1),
            made
                .copy(memory = both)
                .next(sunday.at(17, 45))
                ?.from
                ?.toLocalDate(),
        )
    }

    @Test
    fun `weigh-in is on Sunday morning, unless there is a weight already`() {
        val only = facts.only(ReminderKind.WEIGH_IN)
        assertEquals(sunday.at(8), only.next(monday.at(9))?.from)
        assertEquals(sunday.at(8), only.next(sunday.at(12))?.from)
        assertEquals(sunday.plusWeeks(1).at(8), only.next(sunday.at(12, 1))?.from)
        assertEquals(sunday.plusWeeks(1).at(8), only.copy(lastWeighIn = sunday).next(sunday.at(7))?.from)
    }

    @Test
    fun `a backup is due after a month, and asked for once a month`() {
        val only = facts.only(ReminderKind.BACKUP)
        assertNull("Nothing to lose yet", only.next(monday.at(9)))

        val first = FinishedWorkout("1", "Push A", monday, minutes = 50, sets = 12)
        assertEquals(monday.plusMonths(1).at(12), only.copy(workouts = listOf(first)).next(monday.at(9))?.from)

        val old = only.copy(lastBackup = monday.minusMonths(3))
        assertEquals(monday.at(12), old.next(monday.at(9))?.from)
        val shown = old.copy(memory = ReminderMemory(lastShown = mapOf(ReminderKind.BACKUP to monday)))
        assertEquals(monday.plusMonths(1).at(12), shown.next(monday.at(13))?.from)
    }

    @Test
    fun `a week with a workout is looked back on, on Sunday evening`() {
        val only = facts.only(ReminderKind.LOOK_BACK)
        assertNull("Nothing about a week without a workout", only.next(monday.at(9)))

        val done = FinishedWorkout("1", "Push A", monday, minutes = 50, sets = 12)
        val week = only.copy(workouts = listOf(done))
        val next = checkNotNull(week.next(monday.at(9)))
        assertEquals(sunday.at(19) to sunday.at(22), next.from to next.until)
        assertTrue(week.stillApplies(ReminderKind.LOOK_BACK, sunday))
        assertFalse(only.stillApplies(ReminderKind.LOOK_BACK, sunday))
        assertNull("The next week has none yet", week.next(sunday.at(22, 1)))
        assertNull("Not during a workout", week.copy(isTraining = true).next(sunday.at(19, 5)))
    }

    @Test
    fun `the look back gives way when two others came that day`() {
        val done = FinishedWorkout("1", "Push A", monday, minutes = 50, sets = 12)
        val shown = ReminderMemory(lastShown = mapOf(ReminderKind.WORKOUT to sunday, ReminderKind.WEIGH_IN to sunday))
        val full = facts.copy(workouts = listOf(done), memory = shown, lastBackup = monday)
        assertEquals(monday.plusWeeks(1), full.next(sunday.at(19))?.from?.toLocalDate())
        val one = full.copy(memory = ReminderMemory(lastShown = mapOf(ReminderKind.WEIGH_IN to sunday)))
        assertEquals(ReminderKind.LOOK_BACK, one.next(sunday.at(19))?.kind)
    }

    @Test
    fun `dinner is asked about late in the evening, unless it is logged`() {
        val only = facts.only(ReminderKind.DINNER)
        val next = checkNotNull(only.next(monday.at(9)))
        assertEquals(monday.at(21, 30) to monday.at(22), next.from to next.until)
        assertTrue(only.stillApplies(ReminderKind.DINNER, monday))

        val logged = only.copy(dinners = setOf(monday))
        assertEquals("Tomorrow is another day", monday.plusDays(1).at(21, 30), logged.next(monday.at(21, 30))?.from)
        assertFalse(logged.stillApplies(ReminderKind.DINNER, monday))
    }

    @Test
    fun `water is mentioned once in the afternoon when less than half of the goal is drunk`() {
        val only = facts.only(ReminderKind.WATER)
        assertNull("Without a goal nobody is behind", only.next(monday.at(9)))

        val targets = listOf(DatedTargets(monday, DailyTargets(waterMillilitres = 2_000)))
        val behind = only.copy(targets = targets, water = mapOf(monday to 750))
        val next = checkNotNull(behind.next(monday.at(9)))
        assertEquals(monday.at(16) to monday.at(18), next.from to next.until)
        assertTrue(behind.stillApplies(ReminderKind.WATER, monday))
        assertEquals("Too late to help", monday.plusDays(1).at(16), behind.next(monday.at(18, 1))?.from)

        val half = behind.copy(water = mapOf(monday to 1_000))
        assertEquals(monday.plusDays(1).at(16), half.next(monday.at(9))?.from)
        assertFalse(half.stillApplies(ReminderKind.WATER, monday))
    }

    @Test
    fun `soaking is announced on the evening before`() {
        val only = facts.only(ReminderKind.SOAK)
        assertNull("Nothing has to soak", only.next(monday.at(9)))

        val beans = only.copy(planned = listOf(rajmaOn(monday.plusDays(1))))
        val next = checkNotNull(beans.next(monday.at(9)))
        assertEquals(monday.at(20) to monday.at(22), next.from to next.until)
        assertTrue(beans.stillApplies(ReminderKind.SOAK, monday))
        assertFalse(beans.stillApplies(ReminderKind.SOAK, monday.plusDays(1)))
        assertNull("They would not be soft by lunch", beans.next(monday.at(22, 1)))

        val shown = ReminderMemory(lastShown = mapOf(ReminderKind.SOAK to monday))
        assertNull(beans.copy(memory = shown).next(monday.at(20, 10)))
        val again = beans.copy(memory = shown.copy(againAt = mapOf(ReminderKind.SOAK to monday.at(21, 10))))
        assertEquals(monday.at(21, 10) to true, again.next(monday.at(20, 10))?.let { it.from to it.isSecond })
        assertNull("Off the plan since", again.copy(planned = emptyList()).next(monday.at(20, 10)))
    }

    @Test
    fun `soaking goes before everything else`() {
        val beans = facts.copy(planned = listOf(rajmaOn(sunday.plusDays(1))))
        val first = checkNotNull(beans.next(sunday.at(6)))
        assertEquals("Not the weigh-in at 8", ReminderKind.WORKOUT, first.kind)
        val trained = beans.copy(memory = ReminderMemory(lastShown = mapOf(ReminderKind.WORKOUT to sunday)))
        assertEquals(ReminderKind.SOAK, trained.next(sunday.at(18))?.kind)
    }

    @Test
    fun `a reminder to soak is only promised when it comes`() {
        val on = ReminderChoices(on = setOf(ReminderKind.SOAK))
        val tuesday = monday.plusDays(1)

        fun comes(
            night: LocalDate = monday,
            now: LocalDateTime = monday.at(20, 10),
            choices: ReminderChoices = on,
            memory: ReminderMemory = ReminderMemory(),
        ) = willRemindToSoak(night, now, choices, memory)
        assertTrue(comes())
        assertFalse(comes(choices = ReminderChoices()))
        assertFalse(comes(now = monday.at(22)))

        val shown = ReminderMemory(lastShown = mapOf(ReminderKind.SOAK to monday))
        assertFalse(comes(memory = shown))
        assertTrue(comes(night = tuesday, memory = shown))
        assertTrue(comes(memory = shown.copy(againAt = mapOf(ReminderKind.SOAK to monday.at(21, 10)))))

        val two = ReminderMemory(lastShown = mapOf(ReminderKind.WORKOUT to monday, ReminderKind.BACKUP to monday))
        assertFalse("Two a day at most", comes(memory = two))
        assertTrue(comes(night = tuesday, memory = two))
    }

    @Test
    fun `dinner and water give way to the others`() {
        val targets = listOf(DatedTargets(monday, DailyTargets(waterMillilitres = 2_000)))
        val all = facts.copy(choices = ReminderChoices(on = ReminderKind.entries.toSet()), targets = targets)
        assertEquals("Workout and dinner are the two of the day", ReminderKind.WORKOUT, all.next(monday.at(9))?.kind)
        val eaten = all.copy(dinners = setOf(monday))
        assertEquals(ReminderKind.WATER, eaten.next(monday.at(9))?.kind)
        assertEquals(ReminderKind.WATER, all.next(monday.plusDays(1).at(9))?.kind)
    }

    private fun rajmaOn(date: LocalDate): PlannedMeal {
        val curry = recipe("Rajma curry", food("Rajma", Nutrition()) to 120)
        val soaked = curry.copy(ingredients = curry.ingredients.map { it.copy(soaksOvernight = true) })
        return PlannedMeal("rajma", date, Meal.LUNCH, SingleRecipe(soaked))
    }

    private fun ReminderFacts.only(
        kind: ReminderKind,
        time: LocalTime = LocalTime.of(18, 30),
    ) = copy(choices = ReminderChoices(on = setOf(kind), workoutTime = time))

    private fun LocalDate.at(
        hour: Int,
        minute: Int = 0,
    ): LocalDateTime = atTime(hour, minute)
}
