package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class SupersetTest {
    private val raise = live("raise", group = 1, rest = 30)
    private val pushdown = live("pushdown", group = 1, rest = 75)
    private val curl = live("curl", group = null, rest = 90)

    @Test
    fun `only neighbours with the same number belong together`() {
        assertEquals(
            listOf(listOf("a"), listOf("b", "c"), listOf("d", "e"), listOf("f"), listOf("g")),
            listOf("a" to null, "b" to 1, "c" to 1, "d" to 2, "e" to 2, "f" to null, "g" to null)
                .blocks { it.second }
                .map { block -> block.map { it.first } },
        )
    }

    @Test
    fun `the exercises take turns until all sets are done`() {
        var workout = workout(raise, pushdown, curl)
        val order = mutableListOf<String>()
        while (true) {
            val now = workout.current ?: break
            order += now.id
            workout = workout.log(now.id)
        }
        assertEquals("raise pushdown raise pushdown curl curl", order.joinToString(" "))
    }

    @Test
    fun `the rest comes after the last exercise of a round`() {
        val start = workout(raise, pushdown, curl)
        assertNull(start.restAfter(raise, SetType.WORKING))
        assertEquals("pushdown", start.nextInRound(raise)?.id)

        val half = start.log("raise")
        assertEquals(75, half.restAfter(half.exercises[1], SetType.WORKING))
        assertEquals("The rest is not that of the next set", 75, half.log("pushdown").plannedRest)
    }

    @Test
    fun `starting with the second exercise works the same way`() {
        val start = workout(raise, pushdown)
        assertNull(start.restAfter(pushdown, SetType.WORKING))
        val half = start.log("pushdown")
        assertEquals("raise", half.current?.id)
        assertEquals(75, half.restAfter(half.exercises[0], SetType.WORKING))
    }

    @Test
    fun `a swap in the middle does not upset the turns`() {
        val before = raise.copy(id = "before", plannedSets = 1, supersetGroup = null)
        val swapped = live("fly", group = 1, rest = 30).copy(plannedSets = 1, plannedExerciseId = "raise")
        val workout = workout(before, swapped, pushdown).log("before").log("pushdown")
        assertEquals("fly", workout.current?.id)
        assertEquals("pushdown", workout.nextInRound(swapped)?.id)

        val second = workout.log("fly")
        assertEquals("pushdown", second.current?.id)
        assertNull("The round ends here", second.nextInRound(pushdown))
    }

    @Test
    fun `a longer exercise goes on alone, with a rest`() {
        val workout = workout(raise.copy(plannedSets = 1), pushdown).log("raise").log("pushdown")
        assertEquals("pushdown", workout.current?.id)
        assertNull("The very last set", workout.restAfter(workout.exercises[1], SetType.WORKING))
        assertEquals(75, workout.restAfter(workout.exercises[1], SetType.WARMUP))
    }

    @Test
    fun `a superset moves as one and can be turned, split and thinned out`() {
        val routine =
            Routine("r", "Push A", listOf(planned("bench"), planned("raise", 1, 0), planned("pushdown", 1, 75)))
        assertEquals("raise pushdown bench", routine.withBlockMoved(from = 1, to = 0).order())
        assertEquals("Nowhere to go", routine, routine.withBlockMoved(from = 1, to = 2))

        val turned = routine.withSupersetTurned(1)
        assertEquals("bench pushdown raise", turned.order())
        assertEquals(listOf(90, 0, 75), turned.exercises.map { it.targets.restSeconds })

        assertEquals(listOf(true, false, true), routine.exercises.map(routine::hasRestAfter))
        assertEquals(3, routine.withSupersetSplit(1).blocks.size)
        assertEquals(listOf(null, null), routine.without("raise").exercises.map { it.supersetGroup })
        assertEquals(2, routine.nextSupersetGroup())
    }

    private fun Routine.order() = exercises.joinToString(" ") { it.id }

    private fun planned(
        id: String,
        group: Int? = null,
        rest: Int = 90,
    ) = RoutineExercise(
        id,
        id,
        id,
        LogType.WEIGHT_REPS,
        false,
        true,
        MuscleGroup.CHEST,
        Targets(restSeconds = rest),
        group,
    )

    private fun LiveWorkout.log(id: String): LiveWorkout {
        val set = LoggedSet(SetType.WORKING, weightGrams = 10_000, reps = 12)
        return copy(
            lastLoggedId = id,
            exercises = exercises.map { if (it.id == id) it.copy(logged = it.logged + set) else it },
        )
    }

    private fun workout(vararg exercises: LiveExercise) =
        LiveWorkout(
            "w",
            "push-a",
            "Push A",
            Instant.EPOCH,
            Instant.EPOCH,
            null,
            lastLoggedId = null,
            exercises.toList(),
        )

    private fun live(
        id: String,
        group: Int?,
        rest: Int,
    ) = LiveExercise(
        id = id,
        exerciseId = id,
        name = id,
        logType = LogType.WEIGHT_REPS,
        usesBarbell = false,
        usesWeight = true,
        perHand = false,
        needsWeight = true,
        plannedSets = 2,
        repsMax = 12,
        secondsTarget = null,
        restSeconds = rest,
        startWeightGrams = null,
        supersetGroup = group,
        logged = emptyList(),
        lastTime = emptyList(),
    )
}
