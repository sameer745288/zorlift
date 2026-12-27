package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.WorkoutRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

enum class StartResult { STARTED, ALREADY_OPEN, NOT_SAVED }

/** Never opens a second workout, because the first one would lose its place. */
class StartWorkout
    @Inject
    constructor(
        private val workouts: WorkoutRepository,
    ) {
        suspend operator fun invoke(routineId: String): StartResult =
            when {
                workouts.live.first() != null -> StartResult.ALREADY_OPEN
                workouts.start(routineId) -> StartResult.STARTED
                else -> StartResult.NOT_SAVED
            }
    }
