package io.github.sameer745288.zorlift.planner

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.training.MuscleGroup
import io.github.sameer745288.zorlift.exercise.label
import io.github.sameer745288.zorlift.history.currentLocale
import io.github.sameer745288.zorlift.history.format
import java.time.DayOfWeek
import java.time.format.TextStyle

/** For example "4 hours 30" or "45 minutes". */
@Composable
internal fun lengthText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    if (hours == 0) return pluralStringResource(R.plurals.minutes, rest, rest)
    val whole = pluralStringResource(R.plurals.hours, hours, hours)
    return if (rest == 0) whole else stringResource(R.string.hours_and_minutes, whole, rest)
}

/** For example "Chest, back and legs". */
@Composable
internal fun List<MuscleGroup>.names(): String {
    val locale = currentLocale()
    val names = map { stringResource(it.label).lowercase(locale) }
    return ListFormatter.getInstance(locale).format(names).replaceFirstChar { it.titlecase(locale) }
}

/** Chooses between "is" and "are": "Chest is", but "Legs are" and "Chest and back are". */
internal val List<MuscleGroup>.wordCount: Int
    get() = if (size == 1 && first() in setOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.CORE)) 1 else 2

/** For example "Monday and Tuesday". */
@Composable
internal fun Collection<DayOfWeek>.names(): String {
    val locale = currentLocale()
    return ListFormatter.getInstance(locale).format(map { it.getDisplayName(TextStyle.FULL, locale) })
}
