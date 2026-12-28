package com.example.mediamanager.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mediamanager.di.DataStoreModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

enum class TemperatureUnit(val storageValue: String, val label: String) {
    CELSIUS("celsius", "Celsius"),
    FAHRENHEIT("fahrenheit", "Fahrenheit");

    companion object {
        fun fromStorage(value: String?): TemperatureUnit = entries.firstOrNull { it.storageValue == value } ?: CELSIUS
    }
}

/** Unraid display preferences (iOS `unraidShowMediaStackFirst`, `unraidTemperatureUnit`, `unraidStorageWarningPercent`). */
data class UnraidDisplayPreferences(
    val mediaStackFirst: Boolean = true,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    /** Low-space warning threshold in percent free; 0 disables warnings. Critical is always at 5%. */
    val storageWarningPercent: Int = DEFAULT_WARNING_PERCENT
) {
    val useFahrenheit: Boolean get() = temperatureUnit == TemperatureUnit.FAHRENHEIT

    companion object {
        const val DEFAULT_WARNING_PERCENT = 10
        val WARNING_OPTIONS = listOf(0, 5, 10, 15, 20, 25)
    }
}

/**
 * Stores Unraid display preferences in a dedicated preferences DataStore so clearing API settings
 * does not wipe display preferences and writes do not cause cross-store churn.
 */
@Singleton
class UnraidPreferencesStore @Inject constructor(
    @param:Named(DataStoreModule.UNRAID_PREFERENCES_DATASTORE) private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val MEDIA_STACK_FIRST = booleanPreferencesKey("unraid_media_stack_first")
        val TEMPERATURE_UNIT = stringPreferencesKey("unraid_temperature_unit")
        val STORAGE_WARNING_PERCENT = intPreferencesKey("unraid_storage_warning_percent")
    }

    val preferences: Flow<UnraidDisplayPreferences> = dataStore.data.map { prefs ->
        UnraidDisplayPreferences(
            mediaStackFirst = prefs[Keys.MEDIA_STACK_FIRST] ?: true,
            temperatureUnit = TemperatureUnit.fromStorage(prefs[Keys.TEMPERATURE_UNIT]),
            storageWarningPercent = (prefs[Keys.STORAGE_WARNING_PERCENT] ?: UnraidDisplayPreferences.DEFAULT_WARNING_PERCENT)
                .coerceIn(0, 50)
        )
    }.distinctUntilChanged()

    suspend fun setMediaStackFirst(enabled: Boolean) {
        dataStore.edit { it[Keys.MEDIA_STACK_FIRST] = enabled }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        dataStore.edit { it[Keys.TEMPERATURE_UNIT] = unit.storageValue }
    }

    suspend fun setStorageWarningPercent(percent: Int) {
        dataStore.edit { it[Keys.STORAGE_WARNING_PERCENT] = percent.coerceIn(0, 50) }
    }
}
