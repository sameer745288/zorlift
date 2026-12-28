package io.github.sameer745288.zorlift.workout

import io.github.sameer745288.zorlift.domain.training.NextStep
import io.github.sameer745288.zorlift.domain.training.NextStepRepository
import io.github.sameer745288.zorlift.domain.training.StepAnswer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Keeps the answers with the steps, as the database does. */
class FakeNextStepRepository : NextStepRepository {
    override val afterOpenWorkout = MutableStateFlow<List<NextStep>?>(emptyList())
    var canSave = true
    var startWeight: Int? = null

    override fun after(
        exerciseId: String,
        withOpenWorkout: Boolean,
    ) = afterOpenWorkout.map { steps -> steps?.firstOrNull { it.exerciseId == exerciseId } }

    override suspend fun answer(
        step: NextStep,
        answer: StepAnswer,
    ): Boolean {
        if (canSave) {
            afterOpenWorkout.value =
                afterOpenWorkout.value?.map { if (it.id == step.id) it.copy(answer = answer) else it }
        }
        return canSave
    }

    override suspend fun startWeight(
        routineId: String,
        exerciseId: String,
    ) = startWeight
}
