package io.github.sameer745288.zorlift.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.sameer745288.zorlift.domain.food.Age
import io.github.sameer745288.zorlift.domain.food.BodyAnswers
import io.github.sameer745288.zorlift.domain.food.Formula
import io.github.sameer745288.zorlift.domain.food.UsualDay
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal
import io.github.sameer745288.zorlift.domain.settings.LookAndFeel
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.TrainingTime
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.time.LocalDate

internal val Context.settings by preferencesDataStore("settings")

/** A file that cannot be read must not keep the app from opening, so the settings are then as on the first day. */
internal val DataStore<Preferences>.readable: Flow<Preferences>
    get() = data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

/** Returns false when nothing was saved. A page that closes right after the tap does not stop it. */
internal suspend fun DataStore<Preferences>.change(change: (MutablePreferences) -> Unit): Boolean =
    try {
        withContext(NonCancellable) { edit(change) }
        true
    } catch (_: IOException) {
        false
    }

class DataStoreSettingsRepository internal constructor(
    private val settings: DataStore<Preferences>,
) : SettingsRepository {
    constructor(context: Context) : this(context.settings)

    override val name: Flow<String?> = settings.readable.map { it[SettingKeys.Name] }.distinctUntilChanged()

    override suspend fun changeName(name: String): Boolean =
        settings.change { if (name.isBlank()) it -= SettingKeys.Name else it[SettingKeys.Name] = name.trim() }

    override val aim: Flow<Aim> =
        settings.readable
            .map { Aim(it.oneOf<Goal>(SettingKeys.Goal), it.oneOf<Experience>(SettingKeys.Experience)) }
            .distinctUntilChanged()

    override suspend fun changeAim(aim: Aim): Boolean =
        settings.change {
            it.write(SettingKeys.Goal, aim.goal?.name)
            it.write(SettingKeys.Experience, aim.experience?.name)
        }

    override val trainingTime: Flow<TrainingTime> =
        settings.readable
            .map {
                TrainingTime(
                    daysAWeek = it.number(SettingKeys.DaysAWeek)?.takeIf(TrainingTime.DaysAWeek::contains),
                    minutes = it.number(SettingKeys.Minutes)?.takeIf(TrainingTime.Minutes::contains),
                )
            }.distinctUntilChanged()

    override suspend fun changeTrainingTime(time: TrainingTime): Boolean =
        settings.change {
            it.write(SettingKeys.DaysAWeek, time.daysAWeek)
            it.write(SettingKeys.Minutes, time.minutes)
        }

    override val bodyAnswers: Flow<BodyAnswers> =
        settings.readable
            .map {
                BodyAnswers(
                    heightMillimetres =
                        it.number(SettingKeys.Height)?.takeIf(BodyAnswers.HeightMillimetres::contains),
                    age = it.age(),
                    formula = it.oneOf<Formula>(SettingKeys.Formula),
                    day = it.oneOf<UsualDay>(SettingKeys.UsualDay),
                    workoutsAWeek = it.number(SettingKeys.WorkoutsAWeek)?.takeIf(BodyAnswers.WorkoutsAWeek::contains),
                )
            }.distinctUntilChanged()

    override suspend fun changeBodyAnswers(answers: BodyAnswers): Boolean =
        settings.change {
            it.write(SettingKeys.Height, answers.heightMillimetres)
            it.write(SettingKeys.Age, answers.age?.years)
            it.write(SettingKeys.AgeOn, answers.age?.on)
            it.write(SettingKeys.Formula, answers.formula?.name)
            it.write(SettingKeys.UsualDay, answers.day?.name)
            it.write(SettingKeys.WorkoutsAWeek, answers.workoutsAWeek)
        }

    override val units: Flow<Units> =
        settings.readable
            .map {
                val usual = Units()
                Units(
                    weights = it.oneOf(SettingKeys.Weights) ?: usual.weights,
                    plates = it.oneOf(SettingKeys.Plates) ?: usual.plates,
                    lengths = it.oneOf(SettingKeys.Lengths) ?: usual.lengths,
                )
            }.distinctUntilChanged()

    override suspend fun changeUnits(units: Units): Boolean =
        settings.change {
            it[SettingKeys.Weights] = units.weights.name
            it[SettingKeys.Plates] = units.plates.name
            it[SettingKeys.Lengths] = units.lengths.name
        }

    override val hasStarted: Flow<Boolean> =
        settings.readable.map { it[SettingKeys.HasStarted] ?: false }.distinctUntilChanged()

    override suspend fun start() {
        settings.change { it[SettingKeys.HasStarted] = true }
    }

    override val lookAndFeel: Flow<LookAndFeel> =
        settings.readable
            .map {
                val usual = LookAndFeel()
                LookAndFeel(
                    look = it.oneOf(SettingKeys.Look) ?: usual.look,
                    vibratesAfterRest =
                        it[SettingKeys.VibratesAfterRest]?.toBooleanStrictOrNull() ?: usual.vibratesAfterRest,
                    largerNumbers = it[SettingKeys.LargerNumbers]?.toBooleanStrictOrNull() ?: usual.largerNumbers,
                )
            }.distinctUntilChanged()

    override suspend fun changeLookAndFeel(lookAndFeel: LookAndFeel): Boolean =
        settings.change {
            it[SettingKeys.Look] = lookAndFeel.look.name
            it[SettingKeys.VibratesAfterRest] = lookAndFeel.vibratesAfterRest.toString()
            it[SettingKeys.LargerNumbers] = lookAndFeel.largerNumbers.toString()
        }
}

internal object SettingKeys {
    val Name = stringPreferencesKey("name")
    val Goal = stringPreferencesKey("goal")
    val Experience = stringPreferencesKey("experience")
    val DaysAWeek = stringPreferencesKey("days_a_week")
    val Minutes = stringPreferencesKey("minutes_per_workout")
    val Height = stringPreferencesKey("height_mm")
    val Age = stringPreferencesKey("age")
    val AgeOn = stringPreferencesKey("age_on")
    val Formula = stringPreferencesKey("calorie_formula")
    val UsualDay = stringPreferencesKey("usual_day")
    val WorkoutsAWeek = stringPreferencesKey("workouts_a_week")
    val Weights = stringPreferencesKey("weight_unit")
    val Plates = stringPreferencesKey("plate_unit")
    val Lengths = stringPreferencesKey("length_unit")
    val Look = stringPreferencesKey("look")
    val VibratesAfterRest = stringPreferencesKey("vibrates_after_rest")
    val LargerNumbers = stringPreferencesKey("larger_numbers")

    /** Stays on this phone. */
    val HasStarted = booleanPreferencesKey("has_started")

    /** What moves to a new phone. A new setting has to be added here. */
    val InBackup =
        listOf(
            Name,
            Goal,
            Experience,
            DaysAWeek,
            Minutes,
            Height,
            Age,
            AgeOn,
            Formula,
            UsualDay,
            WorkoutsAWeek,
            Weights,
            Plates,
            Lengths,
            Look,
            VibratesAfterRest,
            LargerNumbers,
        ) + ReminderKeys.InBackup
}

/** A name from a newer version of the app is the same as none. */
private inline fun <reified T : Enum<T>> Preferences.oneOf(key: Preferences.Key<String>): T? =
    enumValues<T>().firstOrNull { it.name == this[key] }

/** The number says little without the day that it was given. */
private fun Preferences.age(): Age? {
    val years = number(SettingKeys.Age)?.takeIf(BodyAnswers.AgeYears::contains) ?: return null
    val on = this[SettingKeys.AgeOn]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    return Age(years, on)
}

private fun Preferences.number(key: Preferences.Key<String>): Int? = this[key]?.toIntOrNull()

internal fun Preferences.forBackup(): JsonObject =
    buildJsonObject { SettingKeys.InBackup.forEach { key -> this@forBackup[key]?.let { put(key.name, it) } } }

/** A setting that is not in the backup goes back to how it is on the first day. */
internal fun MutablePreferences.restoreFrom(backup: JsonObject) =
    SettingKeys.InBackup.forEach { key ->
        val value = (backup[key.name] as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (value.isNullOrBlank()) this -= key else this[key] = value.take(LONGEST_SETTING)
    }

/** A backup can come from anywhere, so a name in it can have any length. */
private const val LONGEST_SETTING = 40
