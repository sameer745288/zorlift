package io.github.sameer745288.zorlift.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity

/**
 * Whether things have to go below each other, because next to each other their words would break in the middle. A narrow
 * phone does that as well as large text.
 */
@Composable
fun isTight(): Boolean = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < LEAST_WIDTH_DP

/** Below it the first words break, for example with 115% text on a phone of 360 dp. */
private const val LEAST_WIDTH_DP = 330
