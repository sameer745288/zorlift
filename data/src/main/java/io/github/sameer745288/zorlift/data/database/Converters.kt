package io.github.sameer745288.zorlift.data.database

import androidx.room3.ColumnTypeConverter
import io.github.sameer745288.zorlift.domain.food.Meal
import java.time.Instant
import java.time.LocalDate

/** Moments are stored as UTC milliseconds and dates as ISO text. Room stores enums by name. */
internal class Converters {
    @ColumnTypeConverter
    fun instantToMillis(value: Instant?): Long? = value?.toEpochMilli()

    @ColumnTypeConverter
    fun millisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @ColumnTypeConverter
    fun dateToText(value: LocalDate?): String? = value?.toString()

    @ColumnTypeConverter
    fun textToDate(value: String?): LocalDate? = value?.let(LocalDate::parse)

    @ColumnTypeConverter
    fun mealsToText(value: List<Meal>): String = value.joinToString(",") { it.name }

    @ColumnTypeConverter
    fun textToMeals(value: String): List<Meal> = value.split(',').filter { it.isNotEmpty() }.map(Meal::valueOf)
}
