package io.github.sameer745288.zorlift.domain.settings

import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** Null when the user did not say. */
    val name: Flow<String?>

    /** Only spaces is the same as no name. Returns false when nothing was saved. */
    suspend fun changeName(name: String): Boolean

    val aim: Flow<Aim>

    /** Returns false when nothing was saved. */
    suspend fun changeAim(aim: Aim): Boolean

    val trainingTime: Flow<TrainingTime>

    /** Returns false when nothing was saved. */
    suspend fun changeTrainingTime(time: TrainingTime): Boolean

    /** For the daily targets. */
    val bodyAnswers: Flow<BodyAnswers>

    /** Returns false when nothing was saved. */
    suspend fun changeBodyAnswers(answers: BodyAnswers): Boolean

    val units: Flow<Units>

    /** Returns false when nothing was saved. */
    suspend fun changeUnits(units: Units): Boolean

    /** Whether the user has been welcomed on this phone. */
    val hasStarted: Flow<Boolean>

    /** At worst the user is welcomed again. */
    suspend fun start()

    val lookAndFeel: Flow<LookAndFeel>

    /** Returns false when nothing was saved. */
    suspend fun changeLookAndFeel(lookAndFeel: LookAndFeel): Boolean
}
