package io.github.sameer745288.zorlift.domain.backup

import io.github.sameer745288.zorlift.domain.training.SetType
import java.time.LocalDate

/** One line in the spreadsheet with the workouts. */
data class ExportedSet(
    val date: LocalDate,
    val workout: String,
    val exercise: String,
    /** Counts from 1, warm-ups too. */
    val number: Int,
    val type: SetType,
    val weightGrams: Int?,
    val perHand: Boolean,
    val reps: Int?,
    val seconds: Int?,
    val repsLeft: Int?,
)

interface ExportRepository {
    /** From finished workouts, the oldest first. */
    suspend fun sets(): List<ExportedSet>

    /** Writes [text] to a file that the user picked. False when it is not all there, and then no file stays behind. */
    suspend fun save(
        destination: String,
        text: String,
    ): Boolean
}

/**
 * For any spreadsheet app. Numbers go in as they are. Null leaves a cell empty.
 * Text that looks like a formula gets a quote in front, so that opening the file never runs it.
 */
fun csv(rows: List<List<Any?>>): String =
    rows.joinToString(separator = "", prefix = BYTE_ORDER_MARK) { row ->
        row.joinToString(",", transform = ::cell) +
            "\r\n"
    }

private fun cell(value: Any?): String {
    if (value !is String) return value?.toString().orEmpty()
    val text = if (value.trimStart().firstOrNull() in FormulaStarts) "'$value" else value
    return if (text.any { it in ",\"\r\n" }) "\"${text.replace("\"", "\"\"")}\"" else text
}

/** Without it Excel shows "é" as two other letters. */
private const val BYTE_ORDER_MARK = "\uFEFF"

private val FormulaStarts = setOf('=', '+', '-', '@')
