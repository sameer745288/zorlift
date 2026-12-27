package io.github.sameer745288.zorlift.routine

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.training.RoutineSummary

/** For example "5 exercises, 16 sets". */
@Composable
internal fun RoutineSummary.size(): String =
    stringResource(
        R.string.exercises_and_sets,
        pluralStringResource(R.plurals.library_count, exercises, exercises),
        pluralStringResource(R.plurals.sets, sets, sets),
    )
