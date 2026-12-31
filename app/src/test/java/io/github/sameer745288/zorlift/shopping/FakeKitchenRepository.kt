package io.github.sameer745288.zorlift.shopping

import io.github.sameer745288.zorlift.domain.food.Kitchen
import io.github.sameer745288.zorlift.domain.food.KitchenRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeKitchenRepository(
    start: Kitchen = Kitchen(),
) : KitchenRepository {
    var canSave = true

    override val kitchen = MutableStateFlow(start)

    override suspend fun change(change: (Kitchen) -> Kitchen): Boolean {
        if (canSave) kitchen.value = change(kitchen.value)
        return canSave
    }
}
