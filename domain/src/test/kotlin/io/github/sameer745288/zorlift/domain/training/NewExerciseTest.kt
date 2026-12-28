package io.github.sameer745288.zorlift.domain.training

import org.junit.Assert.assertEquals
import org.junit.Test

class NewExerciseTest {
    @Test
    fun `only dumbbells with a weight are logged for one hand`() {
        val perHand =
            EquipmentGroup.entries
                .flatMap { equipment ->
                    LogType.entries.map { new(equipment, it) }
                }.filter { it.perHand }
        assertEquals(listOf(new(EquipmentGroup.DUMBBELLS, LogType.WEIGHT_REPS)), perHand)
    }

    @Test
    fun `a weight is asked for only when it is logged`() {
        val asks = LogType.entries.filter { usesWeight(it, new(EquipmentGroup.OTHER, it).loadType) }
        assertEquals(listOf(LogType.WEIGHT_REPS), asks)
    }

    private fun new(
        equipment: EquipmentGroup,
        logType: LogType,
    ) = NewExercise("Landmine press", MuscleGroup.SHOULDERS, equipment, logType)
}
