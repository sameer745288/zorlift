package io.github.sameer745288.zorlift.meals

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.food.Soak
import io.github.sameer745288.zorlift.domain.food.SoakNight
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.nutrition.label
import io.github.sameer745288.zorlift.planner.dayName
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** For example "rajma and kala chana". */
internal fun List<Soak>.names(locale: Locale): String =
    ListFormatter.getInstance(locale).format(map { it.food.name.lowercase(locale) })

/** For example "Soak the rajma on Friday night for Saturday’s lunch." */
@Composable
internal fun soakText(
    soak: SoakNight,
    today: LocalDate,
    /** Not on the page of the meal itself. */
    saysWhatFor: Boolean,
): String {
    val names = soak.soaks.names(currentLocale())
    val night = soak.night.dayName(TextStyle.FULL)
    val planned = soak.meals.first()
    val day = planned.date.dayName(TextStyle.FULL)
    val meal = stringResource(planned.meal.label).lowercase()
    val isTonight = soak.night == today
    return when {
        saysWhatFor && isTonight -> stringResource(R.string.soak_tonight_for, names, day, meal)
        saysWhatFor -> stringResource(R.string.soak_on_for, names, night, day, meal)
        isTonight -> stringResource(R.string.soak_tonight, names)
        else -> stringResource(R.string.soak_on, names, night)
    }
}
