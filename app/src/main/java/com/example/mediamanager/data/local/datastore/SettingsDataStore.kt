package com.example.mediamanager.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import com.google.gson.Gson

@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    secretCipher: SecretCipher,
    private val gson: Gson
) {
    /** Convenience constructor for unit tests without a DI-provided [Gson]. */
    constructor(
        dataStore: DataStore<Preferences>,
        secretCipher: SecretCipher
    ) : this(dataStore, secretCipher, Gson())
    /**
     * API keys, tokens and instance lists (which embed API keys) are stored AES/GCM-encrypted
     * with an Android Keystore key. Legacy plaintext values are migrated on first read.
     */
    private val secrets = SecretPreferences(secretCipher)
    private val migrationMutex = Mutex()
    @Volatile private var secretsMigrated = false

    private object PreferencesKeys {
        val SONARR_URL = stringPreferencesKey("sonarr_url")
        val RADARR_URL = stringPreferencesKey("radarr_url")
        val BAZARR_URL = stringPreferencesKey("bazarr_url")
        val SABNZBD_URL = stringPreferencesKey("sabnzbd_url")
        val UNRAID_URL = stringPreferencesKey("unraid_url")
        val ALERTS_ENABLED = booleanPreferencesKey("alerts_enabled")
        // Connection status keys
        val SONARR_CONNECTED = booleanPreferencesKey("sonarr_connected")
        val RADARR_CONNECTED = booleanPreferencesKey("radarr_connected")
        val BAZARR_CONNECTED = booleanPreferencesKey("bazarr_connected")
        val SABNZBD_CONNECTED = booleanPreferencesKey("sabnzbd_connected")
        val TMDB_CONNECTED = booleanPreferencesKey("tmdb_connected")
        val UNRAID_CONNECTED = booleanPreferencesKey("unraid_connected")

        val MOVIE_DEFAULT_QUALITY_PROFILE_ID = intPreferencesKey("movie_default_quality_profile_id")
        val MOVIE_DEFAULT_ROOT_FOLDER_PATH = stringPreferencesKey("movie_default_root_folder_path")
        val MOVIE_DEFAULT_MONITOR_MODE = stringPreferencesKey("movie_default_monitor_mode")
        val MOVIE_DEFAULT_MINIMUM_AVAILABILITY = stringPreferencesKey("movie_default_minimum_availability")
        val MOVIE_DEFAULT_SEARCH_FOR_MOVIE = booleanPreferencesKey("movie_default_search_for_movie")

        val SERIES_DEFAULT_QUALITY_PROFILE_ID = intPreferencesKey("series_default_quality_profile_id")
        val SERIES_DEFAULT_ROOT_FOLDER_PATH = stringPreferencesKey("series_default_root_folder_path")
        val SERIES_DEFAULT_MONITOR_MODE = stringPreferencesKey("series_default_monitor_mode")
        val SERIES_DEFAULT_SEARCH_FOR_MISSING = booleanPreferencesKey("series_default_search_for_missing")
        val SERIES_DEFAULT_SEARCH_FOR_CUTOFF_UNMET = booleanPreferencesKey("series_default_search_for_cutoff_unmet")
        val SERIES_DEFAULT_TYPE = stringPreferencesKey("series_default_type")
        val SERIES_DEFAULT_SEASON_FOLDER = booleanPreferencesKey("series_default_season_folder")
        val SERIES_DEFAULT_MONITOR_NEW_ITEMS = stringPreferencesKey("series_default_monitor_new_items")
        val MOVIE_DEFAULT_TAG_IDS = stringPreferencesKey("movie_default_tag_ids")
        val SERIES_DEFAULT_MONITORED = booleanPreferencesKey("series_default_monitored")
        val SERIES_DEFAULT_TAG_IDS = stringPreferencesKey("series_default_tag_ids")
        val ACTIVE_SONARR_INSTANCE_ID = stringPreferencesKey("active_sonarr_instance_id")
        val ACTIVE_RADARR_INSTANCE_ID = stringPreferencesKey("active_radarr_instance_id")

        val ALL_KEYS: List<Preferences.Key<*>> = listOf(
            SONARR_URL,
            RADARR_URL,
            BAZARR_URL,
            SABNZBD_URL,
            UNRAID_URL,
            ALERTS_ENABLED,
            SONARR_CONNECTED,
            RADARR_CONNECTED,
            BAZARR_CONNECTED,
            SABNZBD_CONNECTED,
            TMDB_CONNECTED,
            UNRAID_CONNECTED,
            MOVIE_DEFAULT_QUALITY_PROFILE_ID,
            MOVIE_DEFAULT_ROOT_FOLDER_PATH,
            MOVIE_DEFAULT_MONITOR_MODE,
            MOVIE_DEFAULT_MINIMUM_AVAILABILITY,
            MOVIE_DEFAULT_SEARCH_FOR_MOVIE,
            MOVIE_DEFAULT_TAG_IDS,
            SERIES_DEFAULT_QUALITY_PROFILE_ID,
            SERIES_DEFAULT_ROOT_FOLDER_PATH,
            SERIES_DEFAULT_MONITOR_MODE,
            SERIES_DEFAULT_SEARCH_FOR_MISSING,
            SERIES_DEFAULT_SEARCH_FOR_CUTOFF_UNMET,
            SERIES_DEFAULT_TYPE,
            SERIES_DEFAULT_SEASON_FOLDER,
            SERIES_DEFAULT_MONITOR_NEW_ITEMS,
            SERIES_DEFAULT_MONITORED,
            SERIES_DEFAULT_TAG_IDS,
            ACTIVE_SONARR_INSTANCE_ID,
            ACTIVE_RADARR_INSTANCE_ID
        )
    }

    private val observedKeys: List<Preferences.Key<*>> = PreferencesKeys.ALL_KEYS +
        SecretPreferences.ALL_FIELDS.flatMap { listOf(it.encryptedKey, it.legacyPlaintextKey) }

    val apiSettings: Flow<ApiSettings> = dataStore.data
        .onStart { migratePlaintextSecrets() }
        .distinctUntilChanged { old, new -> observedKeys.all { key -> old[key] == new[key] } }
        .map { preferences ->
        ApiSettings(
            sonarrUrl = preferences[PreferencesKeys.SONARR_URL] ?: "",
            sonarrApiKey = secrets.read(preferences, SecretPreferences.SONARR_API_KEY).orEmpty(),
            radarrUrl = preferences[PreferencesKeys.RADARR_URL] ?: "",
            radarrApiKey = secrets.read(preferences, SecretPreferences.RADARR_API_KEY).orEmpty(),
            bazarrUrl = preferences[PreferencesKeys.BAZARR_URL] ?: "",
            bazarrApiKey = secrets.read(preferences, SecretPreferences.BAZARR_API_KEY).orEmpty(),
            sabnzbdUrl = preferences[PreferencesKeys.SABNZBD_URL] ?: "",
            sabnzbdApiKey = secrets.read(preferences, SecretPreferences.SABNZBD_API_KEY).orEmpty(),
            tmdbToken = secrets.read(preferences, SecretPreferences.TMDB_TOKEN).orEmpty(),
            unraidUrl = preferences[PreferencesKeys.UNRAID_URL] ?: "",
            unraidApiKey = secrets.read(preferences, SecretPreferences.UNRAID_API_KEY).orEmpty(),
            alertsEnabled = preferences[PreferencesKeys.ALERTS_ENABLED] ?: false,
            sonarrConnected = preferences[PreferencesKeys.SONARR_CONNECTED],
            radarrConnected = preferences[PreferencesKeys.RADARR_CONNECTED],
            bazarrConnected = preferences[PreferencesKeys.BAZARR_CONNECTED],
            sabnzbdConnected = preferences[PreferencesKeys.SABNZBD_CONNECTED],
            tmdbConnected = preferences[PreferencesKeys.TMDB_CONNECTED],
            unraidConnected = preferences[PreferencesKeys.UNRAID_CONNECTED],
            sonarrInstances = parseInstances(secrets.read(preferences, SecretPreferences.SONARR_INSTANCES)),
            radarrInstances = parseInstances(secrets.read(preferences, SecretPreferences.RADARR_INSTANCES)),
            activeSonarrInstanceId = preferences[PreferencesKeys.ACTIVE_SONARR_INSTANCE_ID] ?: "",
            activeRadarrInstanceId = preferences[PreferencesKeys.ACTIVE_RADARR_INSTANCE_ID] ?: "",
            movieAddDefaults = MovieAddDefaults(
                qualityProfileId = preferences[PreferencesKeys.MOVIE_DEFAULT_QUALITY_PROFILE_ID],
                rootFolderPath = preferences[PreferencesKeys.MOVIE_DEFAULT_ROOT_FOLDER_PATH] ?: "",
                monitorMode = preferences[PreferencesKeys.MOVIE_DEFAULT_MONITOR_MODE]
                    ?: MovieAddDefaults().monitorMode,
                minimumAvailability = preferences[PreferencesKeys.MOVIE_DEFAULT_MINIMUM_AVAILABILITY]
                    ?: MovieAddDefaults().minimumAvailability,
                searchForMovie = preferences[PreferencesKeys.MOVIE_DEFAULT_SEARCH_FOR_MOVIE]
                    ?: MovieAddDefaults().searchForMovie,
                tagIds = parseTagIds(preferences[PreferencesKeys.MOVIE_DEFAULT_TAG_IDS])
            ),
            seriesAddDefaults = SeriesAddDefaults(
                qualityProfileId = preferences[PreferencesKeys.SERIES_DEFAULT_QUALITY_PROFILE_ID],
                rootFolderPath = preferences[PreferencesKeys.SERIES_DEFAULT_ROOT_FOLDER_PATH] ?: "",
                monitorMode = preferences[PreferencesKeys.SERIES_DEFAULT_MONITOR_MODE]
                    ?: SeriesAddDefaults().monitorMode,
                searchForMissingEpisodes = preferences[PreferencesKeys.SERIES_DEFAULT_SEARCH_FOR_MISSING]
                    ?: SeriesAddDefaults().searchForMissingEpisodes,
                searchForCutoffUnmetEpisodes = preferences[PreferencesKeys.SERIES_DEFAULT_SEARCH_FOR_CUTOFF_UNMET]
                    ?: SeriesAddDefaults().searchForCutoffUnmetEpisodes,
                seriesType = preferences[PreferencesKeys.SERIES_DEFAULT_TYPE]
                    ?: SeriesAddDefaults().seriesType,
                seasonFolder = preferences[PreferencesKeys.SERIES_DEFAULT_SEASON_FOLDER]
                    ?: SeriesAddDefaults().seasonFolder,
                monitorNewItems = preferences[PreferencesKeys.SERIES_DEFAULT_MONITOR_NEW_ITEMS]
                    ?: SeriesAddDefaults().monitorNewItems,
                monitored = preferences[PreferencesKeys.SERIES_DEFAULT_MONITORED]
                    ?: SeriesAddDefaults().monitored,
                tagIds = parseTagIds(preferences[PreferencesKeys.SERIES_DEFAULT_TAG_IDS])
            )
        )
    }.distinctUntilChanged()

    suspend fun updateSonarrSettings(url: String, apiKey: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SONARR_URL] = url
            secrets.write(preferences, SecretPreferences.SONARR_API_KEY, apiKey)
        }
    }

    suspend fun updateRadarrSettings(url: String, apiKey: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.RADARR_URL] = url
            secrets.write(preferences, SecretPreferences.RADARR_API_KEY, apiKey)
        }
    }

    suspend fun updateBazarrSettings(url: String, apiKey: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.BAZARR_URL] = url
            secrets.write(preferences, SecretPreferences.BAZARR_API_KEY, apiKey)
        }
    }

    suspend fun updateSabnzbdSettings(url: String, apiKey: String) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SABNZBD_URL] = url
            secrets.write(preferences, SecretPreferences.SABNZBD_API_KEY, apiKey)
        }
    }

    suspend fun updateTmdbSettings(token: String) {
        dataStore.edit { preferences ->
            secrets.write(preferences, SecretPreferences.TMDB_TOKEN, token)
        }
    }

    /** Commit only this connection, and reject a test that raced a server change or restore. */
    suspend fun updateUnraidSettings(
        url: String,
        apiKey: String,
        connected: Boolean? = null,
        expected: ApiSettings? = null
    ): Boolean {
        var saved = false
        dataStore.edit { preferences ->
            if (expected != null) {
                val currentUrl = preferences[PreferencesKeys.UNRAID_URL].orEmpty()
                val currentKey = secrets.read(preferences, SecretPreferences.UNRAID_API_KEY).orEmpty()
                if (currentUrl != expected.unraidUrl || currentKey != expected.unraidApiKey) return@edit
            }
            preferences[PreferencesKeys.UNRAID_URL] = url
            secrets.write(preferences, SecretPreferences.UNRAID_API_KEY, apiKey)
            if (connected == null) preferences.remove(PreferencesKeys.UNRAID_CONNECTED)
            else preferences[PreferencesKeys.UNRAID_CONNECTED] = connected
            saved = true
        }
        return saved
    }

    suspend fun updateAlertsEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.ALERTS_ENABLED] = enabled
        }
    }

    suspend fun updateAllSettings(settings: ApiSettings) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SONARR_URL] = settings.sonarrUrl
            secrets.write(preferences, SecretPreferences.SONARR_API_KEY, settings.sonarrApiKey)
            preferences[PreferencesKeys.RADARR_URL] = settings.radarrUrl
            secrets.write(preferences, SecretPreferences.RADARR_API_KEY, settings.radarrApiKey)
            preferences[PreferencesKeys.BAZARR_URL] = settings.bazarrUrl
            secrets.write(preferences, SecretPreferences.BAZARR_API_KEY, settings.bazarrApiKey)
            preferences[PreferencesKeys.SABNZBD_URL] = settings.sabnzbdUrl
            secrets.write(preferences, SecretPreferences.SABNZBD_API_KEY, settings.sabnzbdApiKey)
            secrets.write(preferences, SecretPreferences.TMDB_TOKEN, settings.tmdbToken)
            preferences[PreferencesKeys.UNRAID_URL] = settings.unraidUrl
            secrets.write(preferences, SecretPreferences.UNRAID_API_KEY, settings.unraidApiKey)
            preferences[PreferencesKeys.ALERTS_ENABLED] = settings.alertsEnabled
            secrets.write(preferences, SecretPreferences.SONARR_INSTANCES, gson.toJson(settings.sonarrInstances))
            secrets.write(preferences, SecretPreferences.RADARR_INSTANCES, gson.toJson(settings.radarrInstances))
            preferences[PreferencesKeys.ACTIVE_SONARR_INSTANCE_ID] = settings.activeSonarrInstanceId
            preferences[PreferencesKeys.ACTIVE_RADARR_INSTANCE_ID] = settings.activeRadarrInstanceId
            // Persist connection status
            settings.sonarrConnected?.let { preferences[PreferencesKeys.SONARR_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.SONARR_CONNECTED)
            settings.radarrConnected?.let { preferences[PreferencesKeys.RADARR_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.RADARR_CONNECTED)
            settings.bazarrConnected?.let { preferences[PreferencesKeys.BAZARR_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.BAZARR_CONNECTED)
            settings.sabnzbdConnected?.let { preferences[PreferencesKeys.SABNZBD_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.SABNZBD_CONNECTED)
            settings.tmdbConnected?.let { preferences[PreferencesKeys.TMDB_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.TMDB_CONNECTED)
            settings.unraidConnected?.let { preferences[PreferencesKeys.UNRAID_CONNECTED] = it }
                ?: preferences.remove(PreferencesKeys.UNRAID_CONNECTED)

            writeMovieAddDefaults(preferences, settings.movieAddDefaults)
            writeSeriesAddDefaults(preferences, settings.seriesAddDefaults)
        }
    }

    suspend fun updateMovieAddDefaults(defaults: MovieAddDefaults) {
        dataStore.edit { preferences ->
            writeMovieAddDefaults(preferences, defaults)
        }
    }

    suspend fun updateSeriesAddDefaults(defaults: SeriesAddDefaults) {
        dataStore.edit { preferences ->
            writeSeriesAddDefaults(preferences, defaults)
        }
    }

    suspend fun updateSonarrInstances(instances: List<ServiceInstance>, activeId: String) {
        dataStore.edit { preferences ->
            val active = instances.firstOrNull { it.id == activeId } ?: instances.firstOrNull()
            secrets.write(preferences, SecretPreferences.SONARR_INSTANCES, gson.toJson(instances))
            preferences[PreferencesKeys.ACTIVE_SONARR_INSTANCE_ID] = active?.id.orEmpty()
            preferences[PreferencesKeys.SONARR_URL] = active?.url.orEmpty()
            secrets.write(preferences, SecretPreferences.SONARR_API_KEY, active?.apiKey.orEmpty())
            preferences.remove(PreferencesKeys.SONARR_CONNECTED)
        }
    }

    suspend fun updateRadarrInstances(instances: List<ServiceInstance>, activeId: String) {
        dataStore.edit { preferences ->
            val active = instances.firstOrNull { it.id == activeId } ?: instances.firstOrNull()
            secrets.write(preferences, SecretPreferences.RADARR_INSTANCES, gson.toJson(instances))
            preferences[PreferencesKeys.ACTIVE_RADARR_INSTANCE_ID] = active?.id.orEmpty()
            preferences[PreferencesKeys.RADARR_URL] = active?.url.orEmpty()
            secrets.write(preferences, SecretPreferences.RADARR_API_KEY, active?.apiKey.orEmpty())
            preferences.remove(PreferencesKeys.RADARR_CONNECTED)
        }
    }

    suspend fun updateSonarrConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.SONARR_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.SONARR_CONNECTED)
            }
        }
    }

    suspend fun updateRadarrConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.RADARR_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.RADARR_CONNECTED)
            }
        }
    }

    suspend fun updateBazarrConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.BAZARR_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.BAZARR_CONNECTED)
            }
        }
    }

    suspend fun updateSabnzbdConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.SABNZBD_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.SABNZBD_CONNECTED)
            }
        }
    }

    suspend fun updateTmdbConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.TMDB_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.TMDB_CONNECTED)
            }
        }
    }

    suspend fun updateUnraidConnectionStatus(connected: Boolean?) {
        dataStore.edit { preferences ->
            if (connected != null) {
                preferences[PreferencesKeys.UNRAID_CONNECTED] = connected
            } else {
                preferences.remove(PreferencesKeys.UNRAID_CONNECTED)
            }
        }
    }

    /**
     * One-time move of legacy plaintext secrets into encrypted storage. Safe to call repeatedly;
     * reads fall back to plaintext until it succeeds.
     */
    private suspend fun migratePlaintextSecrets() {
        if (secretsMigrated) return
        migrationMutex.withLock {
            if (secretsMigrated) return
            try {
                if (secrets.needsMigration(dataStore.data.first())) {
                    val updated = dataStore.edit { preferences -> secrets.migrate(preferences) }
                    secretsMigrated = !secrets.needsMigration(updated)
                } else {
                    secretsMigrated = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keystore or disk failure: keep serving plaintext and retry on the next collection.
            }
        }
    }

    suspend fun clearAllSettings() {
        dataStore.edit { preferences ->
            PreferencesKeys.ALL_KEYS.forEach { key -> preferences.remove(key) }
            SecretPreferences.ALL_FIELDS.forEach { field ->
                preferences.remove(field.legacyPlaintextKey)
                preferences.remove(field.encryptedKey)
            }
        }
    }

    private fun writeMovieAddDefaults(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        defaults: MovieAddDefaults
    ) {
        defaults.qualityProfileId?.let {
            preferences[PreferencesKeys.MOVIE_DEFAULT_QUALITY_PROFILE_ID] = it
        } ?: preferences.remove(PreferencesKeys.MOVIE_DEFAULT_QUALITY_PROFILE_ID)
        preferences[PreferencesKeys.MOVIE_DEFAULT_ROOT_FOLDER_PATH] = defaults.rootFolderPath
        preferences[PreferencesKeys.MOVIE_DEFAULT_MONITOR_MODE] = defaults.monitorMode
        preferences[PreferencesKeys.MOVIE_DEFAULT_MINIMUM_AVAILABILITY] = defaults.minimumAvailability
        preferences[PreferencesKeys.MOVIE_DEFAULT_SEARCH_FOR_MOVIE] = defaults.searchForMovie
        preferences[PreferencesKeys.MOVIE_DEFAULT_TAG_IDS] = defaults.tagIds.joinToString(",")
    }

    private fun parseTagIds(value: String?): List<Int> =
        value.orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }

    private fun parseInstances(json: String?): List<ServiceInstance> = try {
        if (json.isNullOrBlank()) emptyList()
        else gson.fromJson(json, Array<ServiceInstance>::class.java)?.toList().orEmpty()
    } catch (_: Exception) {
        emptyList()
    }

    private fun writeSeriesAddDefaults(
        preferences: androidx.datastore.preferences.core.MutablePreferences,
        defaults: SeriesAddDefaults
    ) {
        defaults.qualityProfileId?.let {
            preferences[PreferencesKeys.SERIES_DEFAULT_QUALITY_PROFILE_ID] = it
        } ?: preferences.remove(PreferencesKeys.SERIES_DEFAULT_QUALITY_PROFILE_ID)
        preferences[PreferencesKeys.SERIES_DEFAULT_ROOT_FOLDER_PATH] = defaults.rootFolderPath
        preferences[PreferencesKeys.SERIES_DEFAULT_MONITOR_MODE] = defaults.monitorMode
        preferences[PreferencesKeys.SERIES_DEFAULT_SEARCH_FOR_MISSING] = defaults.searchForMissingEpisodes
        preferences[PreferencesKeys.SERIES_DEFAULT_SEARCH_FOR_CUTOFF_UNMET] =
            defaults.searchForCutoffUnmetEpisodes
        preferences[PreferencesKeys.SERIES_DEFAULT_TYPE] = defaults.seriesType
        preferences[PreferencesKeys.SERIES_DEFAULT_SEASON_FOLDER] = defaults.seasonFolder
        preferences[PreferencesKeys.SERIES_DEFAULT_MONITOR_NEW_ITEMS] = defaults.monitorNewItems
        preferences[PreferencesKeys.SERIES_DEFAULT_MONITORED] = defaults.monitored
        preferences[PreferencesKeys.SERIES_DEFAULT_TAG_IDS] = defaults.tagIds.joinToString(",")
    }
}
