package io.github.sameer745288.zorlift.welcome

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.StepDots

/** What the app asks after the welcome, before Home. */
enum class FirstStep { GOAL, EQUIPMENT, PLAN }

@Composable
fun FirstStepDots(step: FirstStep) {
    val number = step.ordinal + 1
    val count = FirstStep.entries.size
    StepDots(number, count, stringResource(R.string.first_step, number, count))
}
