package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow

interface RoutineRepository {
    /** In the order the user chose, without removed ones. */
    val all: Flow<List<RoutineSummary>>

    /** The same routines with everything in them. */
    val withExercises: Flow<List<Routine>>

    suspend fun byId(id: String): Routine?

    /** Adds the routine or replaces it. Past workouts keep their own copy. Returns false when it could not be written. */
    suspend fun save(routine: Routine): Boolean

    /** Hides the routine. Its past workouts stay. */
    suspend fun remove(id: String)

    suspend fun reorder(ids: List<String>)
}
