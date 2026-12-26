package io.github.sameer745288.zorlift.designsystem

import java.math.RoundingMode
import java.text.DecimalFormat

/** Writes grams as kilograms with at most two decimals: 72 500 becomes "72.5". */
fun formatKilograms(grams: Int): String =
    DecimalFormat("0.##")
        .apply { roundingMode = RoundingMode.HALF_UP }
        .format(grams.toBigDecimal().movePointLeft(3))
