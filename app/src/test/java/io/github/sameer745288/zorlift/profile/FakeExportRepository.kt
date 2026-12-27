package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.domain.backup.ExportRepository
import io.github.sameer745288.zorlift.domain.backup.ExportedSet

class FakeExportRepository : ExportRepository {
    var sets = emptyList<ExportedSet>()
    var isFull = false
    val files = mutableMapOf<String, String>()

    override suspend fun sets() = sets

    override suspend fun save(
        destination: String,
        text: String,
    ): Boolean {
        if (!isFull) files[destination] = text
        return !isFull
    }
}
