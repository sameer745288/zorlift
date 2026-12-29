package io.github.sameer745288.zorlift.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.sameer745288.zorlift.domain.food.Cooking
import io.github.sameer745288.zorlift.domain.food.CookingRepository
import io.github.sameer745288.zorlift.domain.food.StepTimer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.time.Instant

/** It stays on this phone and in no backup, like the pot itself. */
class DataStoreCookingRepository internal constructor(
    private val settings: DataStore<Preferences>,
) : CookingRepository {
    constructor(context: Context) : this(context.settings)

    override val current: Flow<Cooking?> =
        settings.readable.map { it[Key]?.let(::read) }.distinctUntilChanged()

    override suspend fun change(cooking: Cooking?): Boolean =
        settings.change { saved ->
            if (cooking == null) saved -= Key else saved[Key] = Json.encodeToString(cooking.toSaved())
        }

    /** What another version of the app wrote may not be readable. The user then starts at the first step again. */
    private fun read(text: String): Cooking? =
        try {
            Json.decodeFromString<SavedCooking>(text).toCooking()
        } catch (_: SerializationException) {
            null
        }

    private companion object {
        val Key = stringPreferencesKey("cooking")
    }
}

/** Moments are in milliseconds. */
@Serializable
private data class SavedCooking(
    val recipeId: String,
    val people: Int,
    val step: Int,
    val runningUntil: Map<Int, Long>,
    val pausedSeconds: Map<Int, Int>,
    val changedAt: Long,
) {
    fun toCooking() =
        Cooking(
            recipeId = recipeId,
            people = people,
            step = step,
            timers =
                runningUntil.mapValues { StepTimer.Running(Instant.ofEpochMilli(it.value)) } +
                    pausedSeconds.mapValues { StepTimer.Paused(it.value) },
            changedAt = Instant.ofEpochMilli(changedAt),
        )
}

private fun Cooking.toSaved() =
    SavedCooking(
        recipeId = recipeId,
        people = people,
        step = step,
        runningUntil =
            timers
                .mapNotNull { (step, it) ->
                    (it as? StepTimer.Running)?.let { step to it.endsAt.toEpochMilli() }
                }.toMap(),
        pausedSeconds =
            timers
                .mapNotNull { (step, it) ->
                    (it as? StepTimer.Paused)?.let { step to it.secondsLeft }
                }.toMap(),
        changedAt = changedAt.toEpochMilli(),
    )
