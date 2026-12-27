package io.github.sameer745288.zorlift.body

import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps one entry of each kind a day, as the database does. */
class FakeBodyRepository : BodyRepository {
    var canSave = true

    override val entries = MutableStateFlow(emptyList<BodyEntry>())

    override suspend fun save(entry: BodyEntry): Boolean {
        if (canSave) entries.value = (without(entry) + entry).sortedBy { it.date }
        return canSave
    }

    override suspend fun delete(entry: BodyEntry): Boolean {
        if (canSave) entries.value = without(entry)
        return canSave
    }

    private fun without(entry: BodyEntry) = entries.value.filterNot { it.kind == entry.kind && it.date == entry.date }
}
