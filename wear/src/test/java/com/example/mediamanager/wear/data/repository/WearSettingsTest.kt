package com.example.mediamanager.wear.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WearSettingsTest {

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }

    @Test
    fun `bazarr only setup is considered configured`() {
        val settings = WearSettings(
            bazarrUrl = "https://bazarr.example.com",
            bazarrApiKey = "key"
        )

        assertTrue(settings.isConfigured)
        assertTrue(settings.isBazarrConfigured)
        assertFalse(settings.isRadarrConfigured)
        assertFalse(settings.isSonarrConfigured)
    }

    @Test
    fun `add defaults remain isolated by media type`() {
        val settings = WearSettings(
            radarrDefaultQualityProfileId = 4,
            radarrDefaultQualityProfileName = "HD",
            radarrDefaultRootFolderPath = "/movies",
            sonarrDefaultQualityProfileId = 7,
            sonarrDefaultQualityProfileName = "UHD",
            sonarrDefaultRootFolderPath = "/shows"
        )

        assertTrue(settings.hasAddDefaults("movie"))
        assertTrue(settings.hasAddDefaults("tv"))
        assertEquals(4, settings.defaultQualityProfileId("movie"))
        assertEquals(7, settings.defaultQualityProfileId("tv"))
        assertEquals("/movies", settings.defaultRootFolderPath("movie"))
        assertEquals("/shows", settings.defaultRootFolderPath("tv"))
    }

    @Test
    fun `partial defaults do not enable quick add`() {
        val settings = WearSettings(
            radarrDefaultQualityProfileId = 4,
            sonarrDefaultRootFolderPath = "/shows"
        )

        assertFalse(settings.hasAddDefaults("movie"))
        assertFalse(settings.hasAddDefaults("tv"))
    }

    @Test
    fun `phone sync omitting defaults preserves watch-saved defaults`() = runBlocking {
        val repo = WearSettingsRepositoryImpl(InMemoryPreferencesDataStore())
        repo.saveAddDefaults("movie", 4, "HD-1080p", "/movies")
        repo.saveAddDefaults("tv", 7, "WEB-1080p", "/shows")

        // Simulate phone sync that sends server URLs/keys with blank/null add defaults
        repo.updateSettings(
            WearSettings(
                radarrUrl = "http://radarr.local:7878",
                radarrApiKey = "r-key",
                sonarrUrl = "http://sonarr.local:8989",
                sonarrApiKey = "s-key",
                radarrDefaultQualityProfileId = null,
                radarrDefaultRootFolderPath = "",
                sonarrDefaultQualityProfileId = null,
                sonarrDefaultRootFolderPath = "",
                radarrDefaultsIncluded = true,
                sonarrDefaultsIncluded = true
            )
        )

        val current = repo.settings.first()
        assertEquals(4, current.radarrDefaultQualityProfileId)
        assertEquals("HD-1080p", current.radarrDefaultQualityProfileName)
        assertEquals("/movies", current.radarrDefaultRootFolderPath)
        assertEquals(7, current.sonarrDefaultQualityProfileId)
        assertEquals("WEB-1080p", current.sonarrDefaultQualityProfileName)
        assertEquals("/shows", current.sonarrDefaultRootFolderPath)
    }

    @Test
    fun `phone sync preserves quality profile name when id is unchanged and clears when id changes`() = runBlocking {
        val repo = WearSettingsRepositoryImpl(InMemoryPreferencesDataStore())
        repo.saveAddDefaults("movie", 4, "HD-1080p", "/movies")

        // Same profile ID synced from phone without a name -> keep watch-saved name
        repo.updateSettings(
            WearSettings(
                radarrUrl = "http://radarr.local:7878",
                radarrApiKey = "r-key",
                radarrDefaultQualityProfileId = 4,
                radarrDefaultRootFolderPath = "/movies",
                radarrDefaultsIncluded = true
            )
        )
        assertEquals("HD-1080p", repo.settings.first().radarrDefaultQualityProfileName)

        // Different profile ID synced from phone without a name -> clear stale name
        repo.updateSettings(
            WearSettings(
                radarrUrl = "http://radarr.local:7878",
                radarrApiKey = "r-key",
                radarrDefaultQualityProfileId = 9,
                radarrDefaultRootFolderPath = "/4k-movies",
                radarrDefaultsIncluded = true
            )
        )
        val updated = repo.settings.first()
        assertEquals(9, updated.radarrDefaultQualityProfileId)
        assertEquals("", updated.radarrDefaultQualityProfileName)
        assertEquals("/4k-movies", updated.radarrDefaultRootFolderPath)
    }
}
