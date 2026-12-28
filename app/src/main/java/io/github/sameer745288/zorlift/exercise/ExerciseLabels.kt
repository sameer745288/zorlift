package io.github.sameer745288.zorlift.exercise

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.training.EquipmentGroup
import io.github.sameer745288.zorlift.domain.training.MuscleGroup

@get:StringRes
val EquipmentGroup.label: Int
    get() =
        when (this) {
            EquipmentGroup.NO_EQUIPMENT -> R.string.equipment_none
            EquipmentGroup.BARBELL -> R.string.equipment_barbell
            EquipmentGroup.DUMBBELLS -> R.string.equipment_dumbbells
            EquipmentGroup.CABLE -> R.string.equipment_cable
            EquipmentGroup.MACHINES -> R.string.equipment_machines
            EquipmentGroup.KETTLEBELLS -> R.string.equipment_kettlebells
            EquipmentGroup.BANDS -> R.string.equipment_bands
            EquipmentGroup.BARS -> R.string.equipment_bars
            EquipmentGroup.OTHER -> R.string.equipment_other
        }

@get:DrawableRes
val EquipmentGroup.icon: Int
    get() =
        when (this) {
            EquipmentGroup.NO_EQUIPMENT -> R.drawable.ic_equipment_no_equipment
            EquipmentGroup.BARBELL -> R.drawable.ic_equipment_barbell
            EquipmentGroup.DUMBBELLS -> R.drawable.ic_equipment_dumbbells
            EquipmentGroup.CABLE -> R.drawable.ic_equipment_cable
            EquipmentGroup.MACHINES -> R.drawable.ic_equipment_machines
            EquipmentGroup.KETTLEBELLS -> R.drawable.ic_equipment_kettlebells
            EquipmentGroup.BANDS -> R.drawable.ic_equipment_bands
            EquipmentGroup.BARS -> R.drawable.ic_equipment_bars
            EquipmentGroup.OTHER -> R.drawable.ic_equipment_all
        }

@get:StringRes
val MuscleGroup.label: Int
    get() =
        when (this) {
            MuscleGroup.CHEST -> R.string.muscle_chest
            MuscleGroup.BACK -> R.string.muscle_back
            MuscleGroup.LEGS -> R.string.muscle_legs
            MuscleGroup.SHOULDERS -> R.string.muscle_shoulders
            MuscleGroup.ARMS -> R.string.muscle_arms
            MuscleGroup.CORE -> R.string.muscle_core
        }

/** "Bench press" becomes "bench press", but a Romanian deadlift and a TRX row keep their capitals. */
internal fun String.withinSentence(): String {
    val isName = substringBefore(' ') in setOf("Romanian", "Arnold") || getOrNull(1)?.isUpperCase() == true
    return if (isName) this else replaceFirstChar(Char::lowercase)
}
