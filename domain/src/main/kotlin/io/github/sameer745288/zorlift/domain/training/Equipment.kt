package io.github.sameer745288.zorlift.domain.training

import kotlinx.coroutines.flow.Flow

/** What the user can choose from, in the order of the screen. */
enum class Equipment { DUMBBELLS, BARBELL, BENCH, CABLE, MACHINES, KETTLEBELLS, BANDS, PULL_UP_BAR, OTHER }

val FullGym: Set<Equipment> = Equipment.entries.toSet() - Equipment.OTHER

interface EquipmentRepository {
    /** Null when the user did not say. Empty when the user trains without any. */
    val owned: Flow<Set<Equipment>?>

    /** False when it could not be saved. */
    suspend fun change(owned: Set<Equipment>): Boolean
}

/** Only for sorting. An exercise is never hidden, because the user may train somewhere else today. */
fun Exercise.isPossibleWith(owned: Set<Equipment>?): Boolean = owned == null || owned.containsAll(requires)
