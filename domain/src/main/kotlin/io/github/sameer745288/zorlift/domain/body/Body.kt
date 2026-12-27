package io.github.sameer745288.zorlift.domain.body

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Stored by name in the database. Renaming one needs a migration. */
enum class MeasurementKind { WEIGHT, CHEST, WAIST, UPPER_ARM, THIGH }

/** There is at most one of each kind a day. */
data class BodyEntry(
    val kind: MeasurementKind,
    /** Grams for weight, millimetres for everything else. */
    val value: Int,
    /** The date the user saw. */
    val date: LocalDate,
)

interface BodyRepository {
    /** The oldest comes first. */
    val entries: Flow<List<BodyEntry>>

    /** Replaces what that day already had. Returns false when nothing was saved. */
    suspend fun save(entry: BodyEntry): Boolean

    /** Returns false when nothing was deleted. */
    suspend fun delete(entry: BodyEntry): Boolean
}
