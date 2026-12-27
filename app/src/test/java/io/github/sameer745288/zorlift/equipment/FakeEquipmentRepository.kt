package io.github.sameer745288.zorlift.equipment

import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeEquipmentRepository(
    owned: Set<Equipment>? = null,
) : EquipmentRepository {
    var isFull = false
    override val owned = MutableStateFlow(owned)

    override suspend fun change(owned: Set<Equipment>): Boolean {
        if (!isFull) this.owned.value = owned
        return !isFull
    }
}
