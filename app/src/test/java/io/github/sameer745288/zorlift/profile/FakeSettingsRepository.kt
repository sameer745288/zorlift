package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    name: String? = null,
) : SettingsRepository {
    var canSave = true

    override val name = MutableStateFlow(name)

    override val aim = MutableStateFlow(Aim())

    override suspend fun changeAim(aim: Aim): Boolean {
        if (canSave) this.aim.value = aim
        return canSave
    }

    override val trainingTime = MutableStateFlow(TrainingTime())

    override suspend fun changeTrainingTime(time: TrainingTime): Boolean {
        if (canSave) trainingTime.value = time
        return canSave
    }

    override val bodyAnswers = MutableStateFlow(BodyAnswers())

    override suspend fun changeBodyAnswers(answers: BodyAnswers): Boolean {
        if (canSave) bodyAnswers.value = answers
        return canSave
    }

    override val units = MutableStateFlow(Units())

    override suspend fun changeUnits(units: Units): Boolean {
        if (canSave) this.units.value = units
        return canSave
    }

    override val hasStarted = MutableStateFlow(false)

    override suspend fun start() {
        hasStarted.value = true
    }

    override val lookAndFeel = MutableStateFlow(LookAndFeel())

    override suspend fun changeLookAndFeel(lookAndFeel: LookAndFeel): Boolean {
        if (canSave) this.lookAndFeel.value = lookAndFeel
        return canSave
    }

    override suspend fun changeName(name: String): Boolean {
        if (canSave) this.name.value = name.trim().ifEmpty { null }
        return canSave
    }
}
