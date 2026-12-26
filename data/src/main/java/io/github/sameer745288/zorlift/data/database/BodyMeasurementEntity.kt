package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import java.time.Instant
import java.time.LocalDate

enum class MeasurementKind { WEIGHT, CHEST, WAIST, UPPER_ARM, THIGH }

@Entity(tableName = "body_measurement", indices = [Index("local_date")])
data class BodyMeasurementEntity(
    @PrimaryKey val id: String,
    val kind: MeasurementKind,
    /** Grams for weight, millimetres for everything else. */
    val value: Int,
    @ColumnInfo("measured_at") val measuredAt: Instant,
    /** The date the user saw. It stays the same after a change of time zone. */
    @ColumnInfo("local_date") val localDate: LocalDate,
    @ColumnInfo("created_at") val createdAt: Instant,
    @ColumnInfo("updated_at") val updatedAt: Instant,
)
