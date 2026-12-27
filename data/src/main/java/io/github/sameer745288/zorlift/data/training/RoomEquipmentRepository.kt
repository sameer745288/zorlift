package io.github.sameer745288.zorlift.data.training

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.OwnedEquipmentEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Tells "I have nothing" apart from "I did not say", which is an empty table. */
private const val NOTHING = "none"

class RoomEquipmentRepository(
    private val database: ZorliftDatabase,
) : EquipmentRepository {
    private val dao = database.exercises()

    override val owned: Flow<Set<Equipment>?> =
        database.invalidationTracker
            .createFlow("owned_equipment")
            .map { dao.ownedEquipment().ifEmpty { null }?.toEquipment() }
            .distinctUntilChanged()

    override suspend fun change(owned: Set<Equipment>): Boolean =
        try {
            database.withWriteTransaction {
                dao.deleteOwnedEquipment()
                dao.insertOwnedEquipment(
                    owned.map { it.item }.ifEmpty { listOf(NOTHING) }.map(::OwnedEquipmentEntity),
                )
            }
            true
        } catch (_: SQLException) {
            false
        }
}

private val Equipment.item: String
    get() =
        when (this) {
            Equipment.DUMBBELLS -> "dumbbells"
            Equipment.BARBELL -> "barbell"
            Equipment.BENCH -> "bench"
            Equipment.CABLE -> "cable"
            Equipment.MACHINES -> "machines"
            Equipment.KETTLEBELLS -> "kettlebells"
            Equipment.BANDS -> "bands"
            Equipment.PULL_UP_BAR -> "pull-up bar"
            Equipment.OTHER -> "other"
        }

private val byItem =
    Equipment.entries.associateBy { it.item } +
        // The user is not asked about these, so they go with what they are usually found next to.
        mapOf("rack" to Equipment.BARBELL, "parallel bars" to Equipment.PULL_UP_BAR)

/** Skips what this version does not know, for example from a backup of a newer one. */
internal fun List<String>.toEquipment(): Set<Equipment> = mapNotNull { byItem[it] }.toSet()
