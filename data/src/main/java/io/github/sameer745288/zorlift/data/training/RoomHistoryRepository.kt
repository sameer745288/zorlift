package io.github.sameer745288.zorlift.data.training

import io.github.sameer745288.zorlift.data.database.FinishedWorkoutRow
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.FinishedWorkout
import io.github.sameer745288.zorlift.domain.training.HistoryRepository
import io.github.sameer745288.zorlift.domain.training.minutesBetween
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class RoomHistoryRepository(
    database: ZorliftDatabase,
) : HistoryRepository {
    override val workouts: Flow<List<FinishedWorkout>> =
        database.invalidationTracker
            .createFlow("workout_session", "session_exercise", "set_entry")
            .map { database.workouts().finished().map(FinishedWorkoutRow::toWorkout) }
            .distinctUntilChanged()
}

private fun FinishedWorkoutRow.toWorkout() =
    FinishedWorkout(
        id = id,
        routineName = routineName,
        date = localDate,
        minutes = minutesBetween(startedAt, endedAt),
        sets = sets,
    )
