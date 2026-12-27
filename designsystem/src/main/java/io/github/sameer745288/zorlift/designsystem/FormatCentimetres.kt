package io.github.sameer745288.zorlift.designsystem

import java.text.DecimalFormat

/** Writes millimetres as centimetres with at most one decimal: 355 becomes "35.5". */
fun formatCentimetres(millimetres: Int): String =
    DecimalFormat("0.#").format(millimetres.toBigDecimal().movePointLeft(1))
