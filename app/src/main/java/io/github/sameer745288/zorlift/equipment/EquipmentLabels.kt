package io.github.sameer745288.zorlift.equipment

import android.icu.text.ListFormatter
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.training.Equipment
import io.github.sameer745288.zorlift.domain.training.FullGym
import io.github.sameer745288.zorlift.history.currentLocale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@get:StringRes
internal val Equipment.label: Int
    get() =
        when (this) {
            Equipment.DUMBBELLS -> R.string.equipment_dumbbells
            Equipment.BARBELL -> R.string.equipment_barbell
            Equipment.BENCH -> R.string.equipment_bench
            Equipment.CABLE -> R.string.equipment_cable
            Equipment.MACHINES -> R.string.equipment_machines
            Equipment.KETTLEBELLS -> R.string.equipment_kettlebells
            Equipment.BANDS -> R.string.equipment_bands
            Equipment.PULL_UP_BAR -> R.string.equipment_pull_up_bar
            Equipment.OTHER -> R.string.equipment_other
        }

@get:DrawableRes
internal val Equipment.icon: Int
    get() =
        when (this) {
            Equipment.DUMBBELLS -> R.drawable.ic_equipment_dumbbells
            Equipment.BARBELL -> R.drawable.ic_equipment_barbell
            Equipment.BENCH -> R.drawable.ic_equipment_bench
            Equipment.CABLE -> R.drawable.ic_equipment_cable
            Equipment.MACHINES -> R.drawable.ic_equipment_machines
            Equipment.KETTLEBELLS -> R.drawable.ic_equipment_kettlebells
            Equipment.BANDS -> R.drawable.ic_equipment_bands
            Equipment.PULL_UP_BAR -> R.drawable.ic_equipment_bars
            Equipment.OTHER -> R.drawable.ic_equipment_other
        }

/** For example "Full gym" or "Dumbbells, bench". */
@Composable
internal fun equipmentText(owned: Set<Equipment>?): String =
    when {
        owned == null -> {
            stringResource(R.string.equipment_why)
        }

        owned.isEmpty() -> {
            stringResource(R.string.equipment_none)
        }

        owned.containsAll(FullGym) -> {
            stringResource(R.string.equipment_full_gym)
        }

        else -> {
            // In the order of the screen, not in the order of the taps.
            val names = Equipment.entries.filter { it in owned }.map { stringResource(it.label) }
            names.joinToString { if (it == names.first()) it else it.lowercase() }
        }
    }

/** For example "barbell and bench", to use within a sentence. */
@Composable
internal fun Collection<Equipment>.names(): String {
    val locale = currentLocale()
    return ListFormatter.getInstance(locale).format(map { stringResource(it.label).lowercase(locale) })
}
