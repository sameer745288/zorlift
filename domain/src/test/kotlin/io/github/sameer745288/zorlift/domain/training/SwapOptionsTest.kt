package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class SwapOptionsTest {
    private val library =
        listOf(
            exercise("bench", "machine", "push-up", "dips"),
            exercise("machine", "bench", "push-up", "dips"),
            exercise("push-up"),
            exercise("dips"),
        )

    @Test
    fun `the closest comes first, without what the workout already has`() {
        val bench = live("bench")
        assertEquals(listOf("machine", "push-up"), options(bench, live("dips")))
    }

    @Test
    fun `an archived exercise is not offered`() {
        val bench = live("bench")
        val left = library.filterNot { it.id == "machine" }
        assertEquals(listOf("push-up", "dips"), workout(bench).swapOptions(bench, left).map { it.exercise.id })
    }

    @Test
    fun `a swap can be taken back, even with sets logged before it`() {
        val machine = live("machine").copy(plannedExerciseId = "bench")
        assertEquals(listOf("bench", "push-up", "dips"), options(machine, live("bench")))
    }

    @Test
    fun `what the user has the equipment for comes first`() {
        val bench = live("bench")
        val needs = mapOf("machine" to setOf(Equipment.MACHINES), "dips" to setOf(Equipment.PULL_UP_BAR))
        val library = library.map { it.copy(requires = needs[it.id].orEmpty()) }
        val options = workout(bench).swapOptions(bench, library, owned = setOf(Equipment.PULL_UP_BAR))
        assertEquals(listOf("push-up", "dips", "machine"), options.map { it.exercise.id })
    }

    @Test
    fun `an exercise of the user swaps with the same muscle`() {
        val own = exercise("floor-press").copy(isOwn = true)
        val squat = exercise("squat").copy(muscleGroup = MuscleGroup.LEGS)
        val all = library + squat + own

        val away = workout(live("floor-press")).swapOptions(live("floor-press"), all)
        assertEquals(library.map { SwapOption(it, reason = null) }, away)
        val back = workout(live("machine")).swapOptions(live("machine"), all)
        assertEquals(listOf("bench", "push-up", "dips", "floor-press"), back.map { it.exercise.id })
        assertEquals(listOf("Why bench", "Why push-up", "Why dips", null), back.map { it.reason })
    }

    private fun options(
        exercise: LiveExercise,
        other: LiveExercise,
    ) = workout(other, exercise).swapOptions(exercise, library).map { it.exercise.id }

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

    private fun exercise(
        id: String,
        vararg swaps: String,
    ) = Exercise(
        id = id,
        name = id,
        equipment = EquipmentGroup.OTHER,
        muscleGroup = MuscleGroup.CHEST,
        logType = LogType.WEIGHT_REPS,
        loadType = LoadType.EXTERNAL,
        muscles = listOf("chest"),
        needs = null,
        steps = emptyList(),
        tip = null,
        demoId = null,
        swaps = swaps.map { Swap(it, "Why $it") },
    )

    private fun live(id: String) =
        LiveExercise(
            id = "live-$id",
            exerciseId = id,
            name = id,
            logType = LogType.WEIGHT_REPS,
            usesBarbell = false,
            usesWeight = true,
            perHand = false,
            needsWeight = true,
            plannedSets = 3,
            repsMax = 12,
            secondsTarget = null,
            restSeconds = 90,
            startWeightGrams = null,
            supersetGroup = null,
            logged = emptyList(),
            lastTime = emptyList(),
        )
}
