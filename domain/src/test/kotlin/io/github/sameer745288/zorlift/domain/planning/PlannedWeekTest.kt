package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PlannedWeekTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val saturday = monday.plusDays(5)

    /** The week from the design. */
    private val plan =
        Plan(
            id = "ppl",
            name = "Push pull legs",
            startDate = LocalDate.of(2026, 11, 2),
            weeks = null,
            days =
                mapOf(
                    DayOfWeek.MONDAY to routine("Pull A"),
                    DayOfWeek.WEDNESDAY to routine("Legs A"),
                    DayOfWeek.THURSDAY to routine("Push B"),
                    DayOfWeek.FRIDAY to routine("Pull B"),
                    DayOfWeek.SATURDAY to routine("Push A"),
                ),
        )
    private val done = listOf(done("Pull A", 0), done("Legs A", 2), done("Pull B", 4))

    @Test
    fun `a week shows what is done, what is not and what is today`() {
        assertEquals(
            listOf("Pull A DONE", "Legs A DONE", "Push B NOT_DONE", "Pull B DONE", "Push A TODAY"),
            plan.shown(),
        )
        assertEquals(List(5) { "COMING" }, plan.week(monday.plusWeeks(1), done, saturday).map { it.status.name })
    }

    @Test
    fun `a workout that was moved is only in its new week`() {
        val moved = plan.copy(changes = listOf(PlanChange(monday.plusDays(3), newDate = monday.plusDays(7))))
        assertEquals(listOf("Pull A DONE", "Legs A DONE", "Pull B DONE", "Push A TODAY"), moved.shown())
        val next = moved.week(monday.plusWeeks(1), done, saturday).filter { it.date == monday.plusDays(7) }
        assertEquals(listOf("Push B", "Pull A"), next.map { it.routine.name })
    }

    @Test
    fun `a workout that was let go stays in its week`() {
        val change = PlanChange(monday.plusDays(3), newDate = null)
        assertEquals("Push B LET_GO", plan.copy(changes = listOf(change)).shown()[2])
        val later = done + done("Push B", 5)
        assertEquals("Done after all", "Push B DONE", plan.copy(changes = listOf(change)).shown(later)[2])
    }

    @Test
    fun `the same routine on another day of the week counts, but only once`() {
        val twice = plan.copy(days = mapOf(DayOfWeek.MONDAY to routine("Full"), DayOfWeek.THURSDAY to routine("Full")))
        assertEquals(listOf("Full DONE", "Full NOT_DONE"), twice.shown(listOf(done("Full", 1))))
        assertEquals(listOf("Full NOT_DONE", "Full DONE"), twice.shown(listOf(done("Full", 3))))
        assertEquals(listOf("Full DONE", "Full DONE"), twice.shown(listOf(done("Full", 3), done("Full", 4))))
    }

    @Test
    fun `nothing is planned before the start and after the last week`() {
        val short = plan.copy(startDate = monday.plusDays(3), weeks = 1)
        assertEquals(listOf("Push B NOT_DONE", "Pull B DONE", "Push A TODAY"), short.shown())
        assertEquals(
            listOf("Pull A", "Legs A"),
            short.week(monday.plusWeeks(1), done, saturday).map { it.routine.name },
        )
        assertEquals(emptyList<PlannedWorkout>(), short.week(monday.plusWeeks(2), done, saturday))
    }

    @Test
    fun `editing the plan says nothing about the days before`() {
        val friday = monday.plusDays(4)
        val edited = plan.copy(days = plan.days + (DayOfWeek.TUESDAY to routine("Pull B")), changedOn = friday)
        assertEquals(listOf("Pull A DONE", "Legs A DONE", "Pull B DONE", "Push A TODAY"), edited.shown())

        val saturdayOnly = plan.copy(days = mapOf(DayOfWeek.SATURDAY to routine("Pull A")), changedOn = friday)
        assertEquals("Monday's workout was for Monday", listOf("Pull A TODAY"), saturdayOnly.shown())
    }

    @Test
    fun `the next workout is today's, and then the one after it`() {
        assertEquals("Push A" to saturday, plan.next(done))
        assertEquals("Pull A" to monday.plusDays(7), plan.next(done + done("Push A", 5)))
        assertNull(plan.copy(days = emptyMap()).nextUp(done, saturday))
        assertNull(plan.copy(startDate = monday.minusWeeks(1), weeks = 1).nextUp(done, saturday))
    }

    @Test
    fun `coming up leaves out today and goes on into the next weeks`() {
        val names = plan.comingUp(done, saturday, count = 3).map { it.routine.name to it.date }
        val next = monday.plusDays(7)
        assertEquals(listOf("Pull A" to next, "Legs A" to next.plusDays(2), "Push B" to next.plusDays(3)), names)

        val weekly = plan.copy(days = mapOf(DayOfWeek.MONDAY to routine("Pull A")))
        assertEquals(3, weekly.comingUp(done, saturday, count = 3).size)
        assertEquals(1, weekly.copy(startDate = monday, weeks = 2).comingUp(done, saturday, count = 3).size)
    }

    private fun Plan.next(workouts: List<FinishedWorkout>) =
        nextUp(workouts, saturday)?.let { it.routine.name to it.date }

    @Test
    fun `the free day is the first one without a workout`() {
        assertEquals("Sunday", monday.plusDays(6), plan.freeDay(done, saturday))
        assertEquals("Tuesday, because Sunday was used", monday.plusDays(8), plan.freeDay(done, monday.plusDays(7)))
        assertEquals(
            "Not today, that is done",
            monday.plusDays(8),
            plan.freeDay(done + done("Quick", 6), monday.plusDays(6)),
        )
        val full = plan.copy(days = DayOfWeek.entries.associateWith { routine("Full") })
        assertNull(full.freeDay(done, saturday))
        val letGo = full.copy(changes = listOf(PlanChange(monday.plusDays(6), newDate = null)))
        assertEquals(monday.plusDays(6), letGo.freeDay(done, saturday))
    }

    @Test
    fun `the next plan takes over on its first day`() {
        val next =
            Plan(
                id = "full",
                name = "Full body",
                startDate = monday.plusDays(9),
                weeks = null,
                days = mapOf(DayOfWeek.MONDAY to routine("Full"), DayOfWeek.WEDNESDAY to routine("Full")),
                changedOn = monday,
            )
        val both = Schedule(listOf(plan, next))
        assertEquals("ppl" to "full", both.now(saturday)?.id to both.next(saturday)?.id)
        assertEquals(
            listOf("Pull A", "Full"),
            both.week(monday.plusWeeks(1), done, saturday).map { it.routine.name },
        )
        assertEquals(listOf("Pull A", "Full", "Full"), both.comingUp(done, saturday, count = 3).map { it.routine.name })
        assertEquals("full", both.now(next.startDate)?.id)
        assertNull(both.next(next.startDate))
        assertNull("Nothing to do before it starts", Schedule(listOf(next)).nextUp(done, saturday))

        val early = done("Full", 7)
        val first = Schedule(listOf(next)).week(monday.plusWeeks(1), listOf(early), today = next.startDate)
        assertEquals("Done before the plan began", listOf(PlannedStatus.TODAY), first.map { it.status })
    }

    @Test
    fun `a next plan without days does not end the one of today`() {
        val empty = plan.copy(id = "empty", startDate = monday.plusWeeks(1), days = emptyMap())
        assertNull(Schedule(listOf(plan, empty)).next(saturday))
    }

    private fun Plan.week(
        monday: LocalDate,
        workouts: List<FinishedWorkout>,
        today: LocalDate,
    ) = Schedule(listOf(this)).week(monday, workouts, today)

    private fun Plan.nextUp(
        workouts: List<FinishedWorkout>,
        today: LocalDate,
    ) = Schedule(listOf(this)).nextUp(workouts, today)

    private fun Plan.comingUp(
        workouts: List<FinishedWorkout>,
        today: LocalDate,
        count: Int,
    ) = Schedule(listOf(this)).comingUp(workouts, today, count)

    private fun Plan.freeDay(
        workouts: List<FinishedWorkout>,
        today: LocalDate,
    ) = Schedule(listOf(this)).freeDay(workouts, today)

    private fun Plan.shown(workouts: List<FinishedWorkout> = done) =
        week(monday, workouts, saturday).map { "${it.routine.name} ${it.status}" }

    private fun routine(name: String) = PlannedRoutine(id = name, name = name)

    private fun done(
        routine: String,
        day: Long,
    ) = FinishedWorkout("$routine $day", routine, monday.plusDays(day), minutes = 50, sets = 16, routineId = routine)
}
