package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseSectionsTest {
    private val library =
        listOf(
            exercise("dips", EquipmentGroup.BARS, MuscleGroup.CHEST),
            exercise("push-up", EquipmentGroup.NO_EQUIPMENT, MuscleGroup.CHEST),
            exercise("squat", EquipmentGroup.NO_EQUIPMENT, MuscleGroup.LEGS),
            exercise("bench-press", EquipmentGroup.BARBELL, MuscleGroup.CHEST),
        )

    @Test
    fun `groups by equipment in a fixed order and keeps the order inside a group`() {
        assertEquals(
            listOf(
                EquipmentGroup.NO_EQUIPMENT to listOf("push-up", "squat"),
                EquipmentGroup.BARBELL to listOf("bench-press"),
                EquipmentGroup.BARS to listOf("dips"),
            ),
            library.sections().ids(),
        )
    }

    @Test
    fun `both filters work together and leave out empty groups`() {
        assertEquals(
            listOf(EquipmentGroup.NO_EQUIPMENT to listOf("push-up")),
            library.sections(EquipmentGroup.NO_EQUIPMENT, MuscleGroup.CHEST).ids(),
        )
        assertEquals(emptyList<Any>(), library.sections(EquipmentGroup.BARBELL, MuscleGroup.LEGS))
    }

    private fun List<ExerciseSection>.ids() = map { section -> section.equipment to section.exercises.map { it.id } }

    private fun exercise(
        id: String,
        equipment: EquipmentGroup,
        muscle: MuscleGroup,
    ) = Exercise(id, id, equipment, muscle, LogType.REPS, LoadType.NONE, emptyList(), null, emptyList(), null, null)
}
