package com.example.mediamanager.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.util.serviceCacheKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Release types shown by Release Radar (iOS `ReleaseRadarFilter`). */
enum class ReleaseRadarFilter(val label: String) {
    THEATERS("Theaters"),
    DIGITAL("Digital"),
    PHYSICAL("Physical"),
    TV_EPISODES("TV Episodes")
}

/**
 * Titles the user follows in Release Radar plus the enabled release-type filters.
 * Followed IDs are Radarr movie IDs / Sonarr series IDs.
 */
interface ReleaseRadarRepository {
    val followedMovieIds: Flow<Set<Int>>
    val followedSeriesIds: Flow<Set<Int>>
    val enabledFilters: Flow<Set<ReleaseRadarFilter>>

    suspend fun toggleMovie(id: Int)
    suspend fun toggleSeries(id: Int)
    suspend fun setFilterEnabled(filter: ReleaseRadarFilter, enabled: Boolean)
}

private val Context.releaseRadarDataStore: DataStore<Preferences> by preferencesDataStore(name = "release_radar")

@Singleton
class ReleaseRadarRepositoryImpl internal constructor(
    private val dataStore: DataStore<Preferences>,
    settings: Flow<ApiSettings>
) : ReleaseRadarRepository {

    @Inject
    constructor(@ApplicationContext context: Context, settings: SettingsDataStore) :
        this(context.releaseRadarDataStore, settings.apiSettings)

    private val movies = settings.map { if (it.isRadarrConfigured) it.radarrUrl else null }
    private val shows = settings.map { if (it.isSonarrConfigured) it.sonarrUrl else null }

    override val followedMovieIds = follows(movies, MOVIE_IDS)
    override val followedSeriesIds = follows(shows, SERIES_IDS)

    // IDs are local to a server. Bind legacy follows to the first configured endpoint once.
    private fun scopedKey(base: Preferences.Key<Set<String>>, url: String) =
        stringSetPreferencesKey(serviceCacheKey(url, "", base.name))

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun follows(urls: Flow<String?>, base: Preferences.Key<Set<String>>): Flow<Set<Int>> =
        urls.distinctUntilChanged().flatMapLatest { url ->
            if (url == null) return@flatMapLatest flowOf(emptySet<Int>())
            val key = scopedKey(base, url)
            dataStore.edit { prefs ->
                prefs.remove(base)?.let { prefs[key] = prefs[key].orEmpty() + it }
            }
            dataStore.data.map { it[key].toIdSet() }
        }.distinctUntilChanged()

    override val enabledFilters: Flow<Set<ReleaseRadarFilter>> = dataStore.data
        .map { prefs ->
            val stored = prefs[FILTERS] ?: return@map ReleaseRadarFilter.entries.toSet()
            stored.mapNotNull { name -> ReleaseRadarFilter.entries.firstOrNull { it.name == name } }.toSet()
        }
        .distinctUntilChanged()

    override suspend fun toggleMovie(id: Int) = toggle(movies.first(), MOVIE_IDS, id)

    override suspend fun toggleSeries(id: Int) = toggle(shows.first(), SERIES_IDS, id)

    override suspend fun setFilterEnabled(filter: ReleaseRadarFilter, enabled: Boolean) {
        dataStore.edit { prefs ->
            val current = prefs[FILTERS] ?: ReleaseRadarFilter.entries.map { it.name }.toSet()
            prefs[FILTERS] = if (enabled) current + filter.name else current - filter.name
        }
    }

    private suspend fun toggle(url: String?, base: Preferences.Key<Set<String>>, id: Int) {
        if (url == null) return
        val key = scopedKey(base, url)
        dataStore.edit { prefs ->
            val current = prefs[key].orEmpty() + prefs.remove(base).orEmpty()
            val value = id.toString()
            prefs[key] = if (value in current) current - value else current + value
        }
    }

    private fun Set<String>?.toIdSet(): Set<Int> = orEmpty().mapNotNull { it.toIntOrNull() }.toSet()

    private companion object {
        val MOVIE_IDS = stringSetPreferencesKey("followed_movie_ids")
        val SERIES_IDS = stringSetPreferencesKey("followed_series_ids")
        val FILTERS = stringSetPreferencesKey("enabled_filters")
    }
}
