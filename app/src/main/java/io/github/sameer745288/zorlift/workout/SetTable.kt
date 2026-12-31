package io.github.sameer745288.zorlift.workout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.training.LoggedSet
import io.github.sameer745288.zorlift.domain.training.SetType
import io.github.sameer745288.zorlift.spokenWeight
import io.github.sameer745288.zorlift.weightNumber
import io.github.sameer745288.zorlift.weightText

@Composable
fun SetTable(
    rows: List<SetRow>,
    modifier: Modifier = Modifier,
) {
    val colors = ZorliftTheme.colors
    // Large text needs a wider first column, or "Set" touches "Today".
    val number = if (isTight()) 0.2f else 0.14f
    val result = (1 - number) / 2
    Column(modifier.fillMaxWidth()) {
        // Every row says what its numbers mean, so a screen reader does not need the header.
        Row(Modifier.padding(vertical = Spacing.xs).clearAndSetSemantics {}) {
            Cell(stringResource(R.string.table_set), number, colors.ink, FontWeight.Medium)
            Cell(stringResource(R.string.table_today), result, colors.ink, FontWeight.Medium)
            Cell(stringResource(R.string.table_last_time), result, colors.ink, FontWeight.Medium)
        }
        rows.forEach { row ->
            HorizontalDivider(color = colors.line)
            val spoken = row.spoken()
            Row(Modifier.padding(vertical = Spacing.xs).clearAndSetSemantics { contentDescription = spoken }) {
                val reached = row.today != null || row.isNow
                Cell(row.name(), number, colors.mut, FontWeight.Medium)
                Cell(
                    text =
                        when {
                            row.today != null -> row.today.short()
                            row.isNow -> stringResource(R.string.table_now)
                            else -> stringResource(R.string.table_nothing)
                        },
                    share = result,
                    color = if (reached) colors.ink else colors.mut,
                    weight = if (reached) FontWeight.SemiBold else FontWeight.Normal,
                )
                Cell(row.last?.short().orEmpty(), result, colors.mut, FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    share: Float,
    color: Color,
    weight: FontWeight,
) = Text(text, color = color, fontWeight = weight, modifier = Modifier.weight(share))

@Composable
private fun SetRow.name(): String =
    when (type) {
        SetType.WORKING -> number.toString()
        SetType.WARMUP -> stringResource(R.string.table_warmup)
        SetType.DROP -> stringResource(R.string.table_drop)
    }

@Composable
internal fun LoggedSet.short(): String {
    val grams = weightGrams
    val time = seconds?.let(::clock)
    return when {
        grams != null && time != null -> stringResource(R.string.table_weight_time, weightText(grams), time)
        time != null -> time
        grams != null -> stringResource(R.string.table_weight_reps, weightNumber(grams), reps ?: 0)
        else -> (reps ?: 0).toString()
    }
}

/** One sentence for each row, such as "Set 3, now. Last time 72.5 kilograms, 7 reps". */
@Composable
private fun SetRow.spoken(): String {
    val name =
        when (type) {
            SetType.WORKING -> stringResource(R.string.spoken_set, number ?: 0)
            SetType.WARMUP -> stringResource(R.string.set_type_warmup)
            SetType.DROP -> stringResource(R.string.set_type_drop)
        }
    val now =
        when {
            today != null -> today.spoken()
            isNow -> stringResource(R.string.spoken_now)
            else -> stringResource(R.string.spoken_not_yet)
        }
    val before = last?.let { ". " + stringResource(R.string.spoken_last_time, it.spoken()) }.orEmpty()
    return "$name, $now$before"
}

@Composable
internal fun LoggedSet.spoken(): String {
    val weight = weightGrams?.let { spokenWeight(it) }
    val time = seconds?.let { spokenDuration(it) }
    val count = reps ?: 0
    return when {
        weight != null && time != null -> stringResource(R.string.spoken_weight_time, weight, time)
        time != null -> time
        weight != null -> pluralStringResource(R.plurals.spoken_weight_reps, count, weight, count)
        else -> pluralStringResource(R.plurals.spoken_reps, count, count)
    }
}
