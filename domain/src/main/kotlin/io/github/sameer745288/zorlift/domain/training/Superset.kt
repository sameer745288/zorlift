package io.github.sameer745288.zorlift.domain.training

/**
 * Splits a list into the parts that belong together. The exercises of a superset are done in turn and share a
 * [group]. Every other exercise is a block of its own.
 */
fun <T> List<T>.blocks(group: (T) -> Int?): List<List<T>> =
    fold(emptyList()) { blocks, item ->
        val before = blocks.lastOrNull()
        val belongs = before != null && group(item) != null && group(before.last()) == group(item)
        if (before != null && belongs) {
            blocks.dropLast(1).plusElement(before + item)
        } else {
            blocks.plusElement(listOf(item))
        }
    }

val Routine.blocks: List<List<RoutineExercise>> get() = exercises.blocks { it.supersetGroup }

/** Inside a superset there is no rest, only after its last exercise. */
fun Routine.hasRestAfter(exercise: RoutineExercise): Boolean = blocks.any { it.last().id == exercise.id }

fun Routine.withBlockMoved(
    from: Int,
    to: Int,
): Routine = if (to in blocks.indices) copy(exercises = blocks.moved(from, to).flatten()) else this

/** The last one of a superset that is left becomes an ordinary exercise. */
fun Routine.without(exerciseId: String): Routine =
    copy(
        exercises =
            blocks.flatMap { block ->
                val left = block.filterNot { it.id == exerciseId }
                if (left.size == 1) left.map { it.copy(supersetGroup = null) } else left
            },
    )

fun Routine.withSupersetSplit(group: Int): Routine =
    copy(exercises = exercises.map { if (it.supersetGroup == group) it.copy(supersetGroup = null) else it })

/** Does the exercises the other way round. The rest stays at the end, because only the last one has any. */
fun Routine.withSupersetTurned(group: Int): Routine =
    copy(
        exercises =
            blocks.flatMap { block ->
                if (block.first().supersetGroup != group) return@flatMap block
                val rests = block.map { it.targets.restSeconds }
                block.reversed().mapIndexed { index, exercise ->
                    exercise.copy(targets = exercise.targets.withRest(rests[index]))
                }
            },
    )

fun Routine.nextSupersetGroup(): Int = (exercises.mapNotNull { it.supersetGroup }.maxOrNull() ?: 0) + 1

/** The exercises that are done in turn with this one, and this one itself. */
fun LiveWorkout.blockOf(exercise: LiveExercise): List<LiveExercise> =
    blocks.first { block -> block.any { it.id == exercise.id } }

/** The exercise that follows a set of [exercise] without a rest. Null at the end of a round. */
fun LiveWorkout.nextInRound(exercise: LiveExercise): LiveExercise? =
    blockOf(exercise).firstOrNull { it.id != exercise.id && !it.isDone && it.workingSets <= exercise.workingSets }
