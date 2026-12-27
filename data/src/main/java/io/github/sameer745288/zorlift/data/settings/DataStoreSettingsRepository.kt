package io.github.sameer745288.zorlift.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

internal val Context.settings by preferencesDataStore("settings")

/** A file that cannot be read must not keep the app from opening, so the settings are then as on the first day. */
internal val DataStore<Preferences>.readable: Flow<Preferences>
    get() = data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }

class DataStoreSettingsRepository internal constructor(
    private val settings: DataStore<Preferences>,
) : SettingsRepository {
    constructor(context: Context) : this(context.settings)

    override val name: Flow<String?> = settings.readable.map { it[Name] }.distinctUntilChanged()

    override suspend fun changeName(name: String): Boolean =
        change { if (name.isBlank()) it -= Name else it[Name] = name.trim() }

    override val units: Flow<Units> =
        settings.readable
            .map {
                val usual = Units()
                Units(
                    weights = it.oneOf(Weights, usual.weights),
                    plates = it.oneOf(Plates, usual.plates),
                    lengths = it.oneOf(Lengths, usual.lengths),
                )
            }.distinctUntilChanged()

    override suspend fun changeUnits(units: Units): Boolean =
        change {
            it[Weights] = units.weights.name
            it[Plates] = units.plates.name
            it[Lengths] = units.lengths.name
        }

    private suspend fun change(change: (MutablePreferences) -> Unit): Boolean =
        try {
            settings.edit(change)
            true
        } catch (_: IOException) {
            false
        }

    private companion object {
        val Name = stringPreferencesKey("name")
        val Weights = stringPreferencesKey("weight_unit")
        val Plates = stringPreferencesKey("plate_unit")
        val Lengths = stringPreferencesKey("length_unit")

        /** A name from a newer version of the app is the same as none. */
        inline fun <reified T : Enum<T>> Preferences.oneOf(
            key: Preferences.Key<String>,
            usual: T,
        ): T = enumValues<T>().firstOrNull { it.name == this[key] } ?: usual
    }
}
