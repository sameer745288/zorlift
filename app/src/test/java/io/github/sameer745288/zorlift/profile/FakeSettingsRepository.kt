package io.github.sameer745288.zorlift.profile

import io.github.sameer745288.zorlift.domain.settings.SettingsRepository
import io.github.sameer745288.zorlift.domain.settings.Units
import kotlinx.coroutines.flow.MutableStateFlow

class FakeSettingsRepository(
    name: String? = null,
) : SettingsRepository {
    var canSave = true

    override val name = MutableStateFlow(name)

    override val units = MutableStateFlow(Units())

    override suspend fun changeUnits(units: Units): Boolean {
        if (canSave) this.units.value = units
        return canSave
    }

    override suspend fun changeName(name: String): Boolean {
        if (canSave) this.name.value = name.trim().ifEmpty { null }
        return canSave
    }
}
