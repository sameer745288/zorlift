package io.github.sameer745288.zorlift.domain.planning

import io.github.sameer745288.zorlift.domain.training.LogType
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.domain.training.Routine
import io.github.sameer745288.zorlift.domain.training.RoutineExercise
import io.github.sameer745288.zorlift.domain.training.Targets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class WeekCheckTest {
    /** The plan from the design. */
    private val push =
        routine(
            MuscleGroup.CHEST to 4,
            MuscleGroup.SHOULDERS to 3,
            MuscleGroup.CHEST to 3,
            MuscleGroup.SHOULDERS to 3,
            MuscleGroup.ARMS to 3,
        )
    private val pull = routine(MuscleGroup.BACK to 8, MuscleGroup.ARMS to 4, MuscleGroup.CORE to 3)
    private val legs = routine(MuscleGroup.LEGS to 8, MuscleGroup.CORE to 7)
    private val week =
        mapOf(
            DayOfWeek.MONDAY to pull,
            DayOfWeek.WEDNESDAY to legs,
            DayOfWeek.THURSDAY to push,
            DayOfWeek.FRIDAY to pull,
            DayOfWeek.SATURDAY to push,
        )

    @Test
    fun `sets of a week are counted for the one muscle group of each exercise`() {
        val check = week.check()
        assertEquals(5 to 77, check.trainingDays to check.sets)
        assertEquals(
            mapOf(
                MuscleGroup.CHEST to 14,
                MuscleGroup.BACK to 16,
                MuscleGroup.LEGS to 8,
                MuscleGroup.SHOULDERS to 12,
                MuscleGroup.ARMS to 14,
            ),
            check.weeklySets,
        )
        assertEquals(listOf(MuscleGroup.LEGS), check.low)
        assertEquals(
            "Ten is enough",
            emptyList<MuscleGroup>(),
            (
                week +
                    (DayOfWeek.TUESDAY to routine(MuscleGroup.LEGS to 2))
            ).check().low,
        )
    }

    @Test
    fun `the least trained groups are only named when they get too little`() {
        assertEquals(listOf(MuscleGroup.LEGS), week.check().least)
        val upperBody = week - DayOfWeek.WEDNESDAY - DayOfWeek.THURSDAY
        assertEquals("Chest is low as well", listOf(MuscleGroup.LEGS), upperBody.check().least)
        val enough = week + (DayOfWeek.TUESDAY to routine(MuscleGroup.LEGS to 2))
        assertEquals(emptyList<MuscleGroup>(), enough.check().least)
        val even = mapOf(DayOfWeek.MONDAY to routine(MuscleGroup.CHEST to 3, MuscleGroup.BACK to 3))
        assertEquals(listOf(MuscleGroup.LEGS, MuscleGroup.SHOULDERS, MuscleGroup.ARMS), even.check().least)
    }

    @Test
    fun `workouts that take longer than the user has are named once`() {
        val long = push.copy(id = "long")
        val short = routine(MuscleGroup.LEGS to 9).copy(id = "short")
        val days = mapOf(DayOfWeek.MONDAY to long, DayOfWeek.WEDNESDAY to short, DayOfWeek.FRIDAY to long)
        assertEquals("The user did not say", emptyList<Routine>(), days.check().tooLong)
        assertEquals("16 sets take about 55 minutes", listOf(long), days.check(minutes = 45).tooLong)
        assertEquals("Just in time", emptyList<Routine>(), days.check(minutes = 55).tooLong)
    }

    @Test
    fun `a set is added on the day that trains the group most`() {
        assertEquals(DayOfWeek.WEDNESDAY, week.dayWithMost(MuscleGroup.LEGS))
        assertEquals("The first of two equal ones", DayOfWeek.THURSDAY, week.dayWithMost(MuscleGroup.CHEST))
        assertEquals(null, (week - DayOfWeek.WEDNESDAY).dayWithMost(MuscleGroup.LEGS))
    }

    @Test
    fun `the same focus on days next to each other is pointed out, also from Sunday to Monday`() {
        assertEquals(emptyMap<MuscleGroup, Set<DayOfWeek>>(), week.check().repeatedFocus)
        val twice = week + (DayOfWeek.SUNDAY to pull) + (DayOfWeek.TUESDAY to legs)
        assertEquals(
            mapOf(
                MuscleGroup.BACK to setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY),
                MuscleGroup.LEGS to setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY),
            ),
            twice.check().repeatedFocus,
        )
    }

    @Test
    fun `a week needs a rest day`() {
        assertTrue(week.check().hasRestDay)
        assertFalse(
            DayOfWeek.entries
                .associateWith { push }
                .check()
                .hasRestDay,
        )
    }

    @Test
    fun `an even routine has more than one focus, and an empty one has none`() {
        assertEquals(
            setOf(MuscleGroup.CHEST, MuscleGroup.BACK),
            routine(MuscleGroup.BACK to 3, MuscleGroup.CHEST to 3, MuscleGroup.ARMS to 2).focus,
        )
        assertEquals(emptySet<MuscleGroup>(), routine().focus)
    }

    private fun routine(vararg sets: Pair<MuscleGroup, Int>) =
        Routine(
            id = "routine",
            name = "Routine",
            exercises =
                sets.mapIndexed { index, (group, count) ->
                    RoutineExercise(
                        "$index",
                        "$index",
                        "$index",
                        LogType.WEIGHT_REPS,
                        false,
                        true,
                        group,
                        Targets(sets = count),
                    )
                },
        )
}
