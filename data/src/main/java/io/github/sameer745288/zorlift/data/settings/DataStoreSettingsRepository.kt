package io.github.sameer745288.zorlift.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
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
        try {
            settings.edit { if (name.isBlank()) it -= Name else it[Name] = name.trim() }
            true
        } catch (_: IOException) {
            false
        }

    private companion object {
        val Name = stringPreferencesKey("name")
    }
}
