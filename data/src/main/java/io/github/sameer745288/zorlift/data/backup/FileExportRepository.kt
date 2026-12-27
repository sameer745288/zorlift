package io.github.sameer745288.zorlift.data.backup

import android.content.Context
import io.github.sameer745288.zorlift.data.database.ExportRow
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.backup.ExportRepository
import io.github.sameer745288.zorlift.domain.backup.ExportedSet
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class FileExportRepository internal constructor(
    private val database: ZorliftDatabase,
    private val documents: Documents,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ExportRepository {
    constructor(context: Context, database: ZorliftDatabase) : this(database, PickedDocuments(context.contentResolver))

    override suspend fun sets(): List<ExportedSet> = database.workouts().everySet().map(ExportRow::toExported)

    override suspend fun save(
        destination: String,
        text: String,
    ): Boolean =
        withContext(dispatcher) {
            val bytes = text.toByteArray()
            val isSaved =
                try {
                    documents.write(destination).use { it.write(bytes) }
                    // Some places report a full disk only by losing the end of the file.
                    documents.read(destination).use { it.readBytes() }.contentEquals(bytes)
                } catch (_: IOException) {
                    false
                } catch (_: SecurityException) {
                    false
                }
            if (!isSaved) documents.delete(destination)
            isSaved
        }
}

private fun ExportRow.toExported() =
    ExportedSet(
        date = localDate,
        workout = routineName,
        exercise = name,
        number = set.position + 1,
        type = set.type,
        weightGrams = set.weightGrams,
        perHand = perHand,
        reps = set.reps,
        seconds = set.seconds,
        repsLeft = set.repsLeft,
    )
