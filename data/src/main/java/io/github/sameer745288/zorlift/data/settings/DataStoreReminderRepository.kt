package io.github.sameer745288.zorlift.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.sameer745288.zorlift.domain.reminders.ReminderChoices
import io.github.sameer745288.zorlift.domain.reminders.ReminderKind
import io.github.sameer745288.zorlift.domain.reminders.ReminderMemory
import io.github.sameer745288.zorlift.domain.reminders.ReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DataStoreReminderRepository internal constructor(
    private val settings: DataStore<Preferences>,
) : ReminderRepository {
    constructor(context: Context) : this(context.settings)

    override val choices: Flow<ReminderChoices> =
        settings.readable
            .map { saved ->
                val usual = ReminderChoices()
                ReminderChoices(
                    on = ReminderKind.entries.filter { saved[ReminderKeys.isOn(it)].toBoolean() }.toSet(),
                    workoutTime = saved.read(ReminderKeys.WorkoutTime, LocalTime::parse) ?: usual.workoutTime,
                    hidesNumbers = saved[ReminderKeys.HidesNumbers]?.toBooleanStrictOrNull() ?: usual.hidesNumbers,
                    restTimer = saved[ReminderKeys.RestTimer]?.toBooleanStrictOrNull(),
                )
            }.distinctUntilChanged()

    override suspend fun change(choices: ReminderChoices): Boolean =
        settings.change { saved ->
            ReminderKind.entries.forEach { saved[ReminderKeys.isOn(it)] = (it in choices.on).toString() }
            saved[ReminderKeys.WorkoutTime] = choices.workoutTime.toString()
            saved[ReminderKeys.HidesNumbers] = choices.hidesNumbers.toString()
            saved.write(ReminderKeys.RestTimer, choices.restTimer)
        }

    override val memory: Flow<ReminderMemory> = settings.readable.map(Preferences::memory).distinctUntilChanged()

    override suspend fun remember(change: (ReminderMemory) -> ReminderMemory): Boolean =
        settings.change { saved ->
            val memory = change(saved.memory())
            ReminderKind.entries.forEach {
                saved.write(ReminderKeys.lastShown(it), memory.lastShown[it])
                saved.write(ReminderKeys.againAt(it), memory.againAt[it])
            }
            saved.write(ReminderKeys.NotToday, memory.notToday)
        }

    override val hasAsked: Flow<Boolean> =
        settings.readable.map { it[ReminderKeys.HasAsked] ?: false }.distinctUntilChanged()

    override suspend fun asked() {
        settings.change { it[ReminderKeys.HasAsked] = true }
    }
}

internal object ReminderKeys {
    val WorkoutTime = stringPreferencesKey("workout_time")
    val HidesNumbers = stringPreferencesKey("reminders_hide_numbers")
    val RestTimer = stringPreferencesKey("rest_timer")

    /** What moves to a new phone. The others say what happened on this one. */
    val InBackup = ReminderKind.entries.map(::isOn) + WorkoutTime + HidesNumbers + RestTimer

    val NotToday = stringPreferencesKey("reminder_not_today")
    val HasAsked = booleanPreferencesKey("reminders_asked")

    fun isOn(kind: ReminderKind) = stringPreferencesKey("reminder_${kind.name.lowercase()}")

    fun lastShown(kind: ReminderKind) = stringPreferencesKey("reminder_${kind.name.lowercase()}_shown")

    fun againAt(kind: ReminderKind) = stringPreferencesKey("reminder_${kind.name.lowercase()}_again_at")
}

private fun Preferences.memory() =
    ReminderMemory(
        lastShown = readEach(ReminderKeys::lastShown, LocalDate::parse),
        againAt = readEach(ReminderKeys::againAt, LocalDateTime::parse),
        notToday = read(ReminderKeys.NotToday, LocalDate::parse),
    )

/** Without the kinds that have nothing to read. */
private fun <T : Any> Preferences.readEach(
    key: (ReminderKind) -> Preferences.Key<String>,
    parse: (String) -> T,
): Map<ReminderKind, T> = ReminderKind.entries.mapNotNull { kind -> read(key(kind), parse)?.let { kind to it } }.toMap()

/** A backup can come from anywhere, so what cannot be read is the same as nothing. */
private fun <T> Preferences.read(
    key: Preferences.Key<String>,
    parse: (String) -> T,
): T? =
    try {
        this[key]?.let(parse)
    } catch (_: DateTimeException) {
        null
    }

internal fun MutablePreferences.write(
    key: Preferences.Key<String>,
    value: Any?,
) {
    if (value == null) this -= key else this[key] = value.toString()
}
