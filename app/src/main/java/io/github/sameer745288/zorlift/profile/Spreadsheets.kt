package io.github.sameer745288.zorlift.profile

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.body.label
import io.github.sameer745288.zorlift.domain.backup.ExportRepository
import io.github.sameer745288.zorlift.domain.backup.csv
import io.github.sameer745288.zorlift.domain.body.BodyRepository
import io.github.sameer745288.zorlift.domain.body.MeasurementKind
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.symbolText
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import javax.inject.Inject

enum class Spreadsheet { WORKOUTS, BODY }

/** Writes tables for people. A backup is the file to restore from. */
class Spreadsheets
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val exports: ExportRepository,
        private val body: BodyRepository,
        private val settings: SettingsRepository,
        private val work: CoroutineDispatcher,
    ) {
        /** The number of lines below the heading, or null when it was not saved. */
        suspend fun save(
            sheet: Spreadsheet,
            destination: String,
        ): Int? =
            withContext(work) {
                val rows =
                    when (sheet) {
                        Spreadsheet.WORKOUTS -> workouts()
                        Spreadsheet.BODY -> body()
                    }
                (rows.size - 1).takeIf { exports.save(destination, csv(rows)) }
            }

        private suspend fun workouts(): List<List<Any?>> {
            val unit = settings.units.first().weights
            val heading =
                listOf(
                    text(R.string.export_date),
                    text(R.string.export_workout),
                    text(R.string.export_exercise),
                    text(R.string.export_set),
                    text(R.string.export_kind),
                    context.getString(R.string.export_weight, context.getString(unit.symbolText)),
                    text(R.string.export_per_hand),
                    text(R.string.export_reps),
                    text(R.string.export_seconds),
                    text(R.string.export_reps_left),
                )
            val kinds =
                mapOf(
                    SetType.WORKING to text(R.string.set_type_working),
                    SetType.WARMUP to text(R.string.set_type_warmup),
                    SetType.DROP to text(R.string.set_type_drop),
                )
            val yes = text(R.string.export_yes)
            return listOf(heading) +
                exports.sets().map {
                    listOf(
                        it.date,
                        it.workout,
                        it.exercise,
                        it.number,
                        kinds[it.type],
                        it.weightGrams?.let { grams -> unit.numberOf(grams.toLong(), decimals = 2).plain() },
                        yes.takeIf { _ -> it.perHand && it.weightGrams != null },
                        it.reps,
                        it.seconds,
                        it.repsLeft,
                    )
                }
        }

        private suspend fun body(): List<List<Any?>> {
            val units = settings.units.first()
            val heading =
                listOf(R.string.export_date, R.string.export_measurement, R.string.export_value, R.string.export_unit)
            return listOf(heading.map(::text)) +
                body.entries.first().sortedWith(compareBy({ it.date }, { it.kind })).map {
                    val isWeight = it.kind == MeasurementKind.WEIGHT
                    listOf(
                        it.date,
                        text(it.kind.label),
                        if (isWeight) {
                            units.weights.numberOf(it.value.toLong(), decimals = 2).plain()
                        } else {
                            units.lengths.numberOf(it.value).plain()
                        },
                        text(if (isWeight) units.weights.symbolText else units.lengths.symbolText),
                    )
                }
        }

        private fun text(id: Int) = context.getString(id)
    }

/** With a point in every language, because a comma starts the next cell. */
private fun BigDecimal.plain() = BigDecimal(stripTrailingZeros().toPlainString())
