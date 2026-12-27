package io.github.sameer745288.zorlift.data.body

import android.database.SQLException
import androidx.room3.withWriteTransaction
import io.github.sameer745288.zorlift.data.database.BodyMeasurementEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.body.BodyEntry
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.ZoneId
import java.util.UUID

class RoomBodyRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : BodyRepository {
    private val dao = database.body()

    override val entries: Flow<List<BodyEntry>> =
        database.invalidationTracker
            .createFlow("body_measurement")
            .map { dao.all().map { BodyEntry(it.kind, it.value, it.localDate) } }
            .distinctUntilChanged()

    override suspend fun save(entry: BodyEntry): Boolean =
        try {
            database.withWriteTransaction {
                val now = clock.instant()
                dao.delete(entry.kind, entry.date)
                dao.insert(
                    BodyMeasurementEntity(
                        id = UUID.randomUUID().toString(),
                        kind = entry.kind,
                        value = entry.value,
                        // An entry for another day gets the time it is now, on that day.
                        measuredAt = now.atZone(zone()).with(entry.date).toInstant(),
                        localDate = entry.date,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
            true
        } catch (_: SQLException) {
            false
        }

    override suspend fun delete(entry: BodyEntry): Boolean =
        try {
            dao.delete(entry.kind, entry.date) > 0
        } catch (_: SQLException) {
            false
        }
}
