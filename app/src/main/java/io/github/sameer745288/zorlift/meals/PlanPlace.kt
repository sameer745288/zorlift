package io.github.sameer745288.zorlift.meals

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Meal
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.planner.dayName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.TextStyle

/** One meal of a day. A screen can keep it, so the date is a number. */
@Serializable
data class PlanPlace(
    val epochDay: Long,
    val meal: Meal,
) {
    constructor(date: LocalDate, meal: Meal) : this(date.toEpochDay(), meal)

    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
}

/** For example "Dinner, Thursday" or "Dinner, today". */
@Composable
internal fun PlanPlace.text(today: LocalDate): String =
    stringResource(
        R.string.meal_and_day,
        stringResource(meal.label),
        if (date == today) stringResource(R.string.meal_today) else date.dayName(TextStyle.FULL),
    )
