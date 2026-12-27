package io.github.sameer745288.zorlift.domain.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** Null when the user did not say. */
    val name: Flow<String?>

    /** Only spaces is the same as no name. Returns false when nothing was saved. */
    suspend fun changeName(name: String): Boolean

    val units: Flow<Units>

    /** Returns false when nothing was saved. */
    suspend fun changeUnits(units: Units): Boolean

    val lookAndFeel: Flow<LookAndFeel>

    /** Returns false when nothing was saved. */
    suspend fun changeLookAndFeel(lookAndFeel: LookAndFeel): Boolean
}
