package io.github.sameer745288.zorlift.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.LocalUnits
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.training.LoadType
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.Measure
import io.github.sameer745288.zorlift.domain.training.RecordedSet
import io.github.sameer745288.zorlift.short
import io.github.sameer745288.zorlift.symbol
import io.github.sameer745288.zorlift.weightText
import io.github.sameer745288.zorlift.workout.clock
import io.github.sameer745288.zorlift.workout.spoken

/** The large number of an exercise. An estimate gets no decimals, because it is not that exact. */
@Composable
internal fun Measure.number(value: Int): String =
    when (this) {
        Measure.ONE_REP_MAX -> {
            LocalUnits.current.weights
                .numberOf(value.toLong(), decimals = 0)
                .short()
        }

        Measure.REPS -> {
            value.toString()
        }

        Measure.TIME -> {
            clock(value)
        }
    }

/** What the large number is, for example "kg estimated one-rep max". */
@Composable
internal fun Measure.meaning(loadType: LoadType): String =
    when (this) {
        Measure.ONE_REP_MAX -> {
            val withBody = loadType == LoadType.BODYWEIGHT_PLUS || loadType == LoadType.ASSISTED
            stringResource(
                if (withBody) R.string.progress_max_with_body else R.string.progress_max,
                LocalUnits.current.weights.symbol(),
            )
        }

        Measure.REPS -> {
            stringResource(R.string.progress_most_reps)
        }

        Measure.TIME -> {
            stringResource(R.string.progress_longest)
        }
    }

/** For example "9.5 kg", "3 reps" or "0:15". */
@Composable
internal fun Measure.amount(value: Int): String =
    when (this) {
        Measure.ONE_REP_MAX -> weightText(value, decimals = 1)
        Measure.REPS -> pluralStringResource(R.plurals.progress_reps_count, value, value)
        Measure.TIME -> clock(value)
    }

/** The set that made a record, for example "72.5 kg × 8". */
@Composable
internal fun RecordedSet.inWords(): String {
    val weight = weightGrams?.takeIf { it > 0 }?.let { weightText(it) }
    val time = seconds?.let(::clock)
    val count = reps ?: 0
    return when {
        weight != null && time != null -> stringResource(R.string.table_weight_time, weight, time)
        time != null -> time
        weight != null -> stringResource(R.string.progress_weight_reps, weight, count)
        else -> pluralStringResource(R.plurals.progress_reps_count, count, count)
    }
}

/** For a screen reader, such as "72.5 kilograms, 8 reps". */
@Composable
internal fun RecordedSet.spoken(): String =
    LoggedSet(type, weightGrams?.takeIf { it > 0 }, reps, seconds = seconds).spoken()
