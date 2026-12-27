package io.github.sameer745288.zorlift.workout

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** One step of a time to hold. */
const val TIME_STEP_SECONDS = 5

/** Minutes and seconds, such as 2:30. */
fun clock(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

/** Reads the digits as on a microwave, because number keyboards have no colon. Both 1:30 and 130 are 90 seconds. */
internal fun parseClock(text: String): Int? {
    val digits = text.trim().replace(":", "")
    if (digits.length !in 1..4) return null
    return digits.toIntOrNull()?.takeIf { it >= 0 }?.let { it / 100 * 60 + it % 100 }
}

/** For a screen reader, such as "1 minute, 30 seconds". */
@Composable
internal fun spokenDuration(seconds: Int): String {
    val parts =
        listOf(Measure(seconds / 60, MeasureUnit.MINUTE), Measure(seconds % 60, MeasureUnit.SECOND))
            .filter { it.number.toInt() > 0 }
            .ifEmpty { listOf(Measure(0, MeasureUnit.SECOND)) }
    return MeasureFormat
        .getInstance(LocalConfiguration.current.locales[0], MeasureFormat.FormatWidth.WIDE)
        .formatMeasures(*parts.toTypedArray())
}
