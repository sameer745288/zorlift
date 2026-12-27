package io.github.sameer745288.zorlift.data.database

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import java.time.LocalDate

@Dao
interface BodyDao {
    @Insert
    suspend fun insert(entry: BodyMeasurementEntity)

    @Query("SELECT * FROM body_measurement ORDER BY local_date, measured_at")
    suspend fun all(): List<BodyMeasurementEntity>

    /** Returns how many there were. */
    @Query("DELETE FROM body_measurement WHERE kind = :kind AND local_date = :date")
    suspend fun delete(
        kind: MeasurementKind,
        date: LocalDate,
    ): Int
}
