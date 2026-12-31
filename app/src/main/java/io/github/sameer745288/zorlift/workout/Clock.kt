package io.github.sameer745288.zorlift.workout

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R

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

/** For a countdown. TalkBack reads every change of what it rests on, and a new time every second is too much. */
@Composable
internal fun spokenTimeLeft(seconds: Int) = spokenDuration(steadyTimeLeft(seconds))

/** For a time that counts up, as rarely as [spokenTimeLeft]. */
@Composable
internal fun spokenTimeSoFar(seconds: Int) =
    if (seconds < SPOKEN_STEP) {
        stringResource(R.string.spoken_first_seconds, SPOKEN_STEP)
    } else {
        spokenDuration(seconds / SPOKEN_STEP * SPOKEN_STEP)
    }

/** Rounded up to ten seconds, and to a minute when it is still long. */
internal fun steadyTimeLeft(seconds: Int): Int {
    val step = if (seconds > LONG_TIME) 60 else SPOKEN_STEP
    return (seconds + step - 1) / step * step
}

private const val SPOKEN_STEP = 10
private const val LONG_TIME = 5 * 60
