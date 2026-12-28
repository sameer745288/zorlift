package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.Targets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY

class ReadyPlanTest {
    private val a = routine("a", 4, 3, 3, 3, 2, 2)
    private val b = routine("b", 1, 5, 5)
    private val plan =
        ReadyPlan(
            id = "full-body",
            name = "Full body",
            remark = null,
            days = mapOf(MONDAY to a, WEDNESDAY to b, FRIDAY to a),
            requires = emptySet(),
        )

    @Test
    fun `a copy is made of ordinary routines, and a routine on two days stays one`() {
        var count = 0
        val copy = plan.copied { "new-${count++}" }
        assertEquals(listOf("a", "b"), copy.routines.map { it.name })
        assertEquals(copy.days[MONDAY], copy.days[FRIDAY])
        assertEquals(copy.routines.map { it.id }, listOf(copy.days[MONDAY], copy.days[WEDNESDAY]))
        assertEquals("Everything has its own new id", 11, count)
        assertEquals(
            a.exercises.map { it.targets },
            copy.routines
                .first()
                .exercises
                .map { it.targets },
        )
        val ids = copy.routines.flatMap { routine -> routine.exercises.map { it.id } + routine.id }
        assertTrue(ids.all { it.startsWith("new-") } && ids.toSet().size == ids.size)
    }

    @Test
    fun `a name that the user already has gets a number`() {
        assertEquals(listOf("a 3", "b"), plan.copied(taken = listOf("a", "a 2")).routines.map { it.name })
    }

    @Test
    fun `less time takes one set from each exercise, down to two`() {
        assertEquals("17 sets", 60, plan.minutes)
        assertSame(plan, plan.within(60))
        assertSame("Nobody said how much time there is", plan, plan.within(null))

        val short = plan.within(45)
        assertTrue(short.isShortened)
        assertFalse(plan.isShortened)
        assertEquals(listOf(3, 2, 2, 2, 2, 2), short.sets(MONDAY))
        assertEquals("One set is left alone", listOf(1, 4, 4), short.sets(WEDNESDAY))
        assertEquals(45, short.minutes)
        assertEquals("Shorter than that is not possible", 45, plan.within(30).minutes)
    }

    private fun ReadyPlan.sets(day: DayOfWeek) = days.getValue(day).exercises.map { it.targets.sets }

    private fun routine(
        name: String,
        vararg sets: Int,
    ) = Routine(
        id = name,
        name = name,
        exercises =
            sets.mapIndexed { index, count ->
                RoutineExercise(
                    id = "$name-$index",
                    exerciseId = "exercise",
                    name = "Exercise",
                    logType = LogType.WEIGHT_REPS,
                    usesBarbell = false,
                    usesWeight = true,
                    muscleGroup = MuscleGroup.CHEST,
                    targets = Targets(sets = count),
                )
            },
    )
}
