package io.github.sameer745288.zorlift.workout

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration

/** Minutes and seconds, such as 2:30. */
fun clock(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)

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
