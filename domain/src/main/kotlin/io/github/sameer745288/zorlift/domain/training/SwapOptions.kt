package io.github.sameer745288.zorlift.domain.training

data class SwapOption(
    val exercise: Exercise,
    val reason: String,
)

/**
 * What can take the place of [exercise]. What the user can do with the [owned] equipment comes first. Leaves out what
 * the workout already has, except for the exercise that was swapped away here, so that a swap can be taken back.
 */
fun LiveWorkout.swapOptions(
    exercise: LiveExercise,
    library: List<Exercise>,
    owned: Set<Equipment>? = null,
): List<SwapOption> {
    val taken = exercises.filter { it.plannedExerciseId != exercise.plannedExerciseId }.map { it.exerciseId }
    val byId = library.associateBy { it.id }
    return byId[exercise.exerciseId]
        ?.swaps
        .orEmpty()
        .filterNot { it.exerciseId in taken }
        .mapNotNull { swap -> byId[swap.exerciseId]?.let { SwapOption(it, swap.reason) } }
        .sortedBy { !it.exercise.isPossibleWith(owned) }
}
