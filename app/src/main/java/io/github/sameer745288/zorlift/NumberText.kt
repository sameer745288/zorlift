package io.github.sameer745288.zorlift

import android.icu.text.MessageFormat
import androidx.compose.runtime.Composable
import io.github.sameer745288.zorlift.history.currentLocale
import java.text.NumberFormat

/** For example "2,750". */
@Composable
internal fun wholeNumber(number: Int): String = NumberFormat.getIntegerInstance(currentLocale()).format(number)

/** For example "three", or "Three" for the start of a sentence. */
@Composable
internal fun numberInWords(
    count: Int,
    isAtStart: Boolean = false,
): String {
    val locale = currentLocale()
    val word = MessageFormat("{0,spellout}", locale).format(arrayOf(count))
    return if (isAtStart) word.replaceFirstChar { it.titlecase(locale) } else word
}
