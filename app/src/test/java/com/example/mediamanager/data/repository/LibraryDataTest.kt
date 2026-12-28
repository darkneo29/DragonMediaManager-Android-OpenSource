package com.example.mediamanager.data.repository

import com.example.mediamanager.data.local.datastore.LibraryKind
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.data.local.datastore.LibraryViewPreferences
import com.example.mediamanager.testutil.MemoryPreferences
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.mediamanager.testutil.testSettingsDataStore
import org.junit.Test

class LibraryDataTest {
    @Test fun followsMigrateOnceAndSurviveSwitchingBack() = runTest {
        val store = MemoryPreferences()
        store.edit {
            it[stringSetPreferencesKey("followed_movie_ids")] = setOf("8")
            it[stringSetPreferencesKey("followed_series_ids")] = setOf("9")
        }
        val settings = testSettingsDataStore()
        val repo = ReleaseRadarRepositoryImpl(store, settings.apiSettings)
        assertTrue(repo.followedMovieIds.first().isEmpty())
        settings.updateRadarrSettings("https://a.test/", "key")
        settings.updateSonarrSettings("https://b.test", "key")
        assertEquals(setOf(8), repo.followedMovieIds.first())
        assertEquals(setOf(9), repo.followedSeriesIds.first())
        settings.updateRadarrSettings("https://other.test", "key")
        assertTrue(repo.followedMovieIds.first().isEmpty())
        assertEquals(setOf(9), repo.followedSeriesIds.first())
        repo.toggleMovie(7)
        settings.updateRadarrSettings("https://a.test", "rotated")
        settings.updateSonarrSettings("https://other.test", "key")
        assertEquals(setOf(8), repo.followedMovieIds.first())
        assertTrue(repo.followedSeriesIds.first().isEmpty())
        settings.updateRadarrSettings("https://other.test", "key")
        assertEquals(setOf(7), repo.followedMovieIds.first())
    }


    @Test fun releaseRadarTogglesFollowsAndFilters() = runTest {
        val settings = testSettingsDataStore()
        settings.updateRadarrSettings("https://a.test", "key")
        settings.updateSonarrSettings("https://b.test", "key")
        val repo = ReleaseRadarRepositoryImpl(MemoryPreferences(), settings.apiSettings)
        assertTrue(repo.followedMovieIds.first().isEmpty())
        assertEquals(ReleaseRadarFilter.entries.toSet(), repo.enabledFilters.first())
        repo.toggleMovie(5)
        repo.toggleSeries(9)
        repo.toggleMovie(6)
        repo.toggleMovie(5)
        assertEquals(setOf(6), repo.followedMovieIds.first())
        assertEquals(setOf(9), repo.followedSeriesIds.first())
        repo.setFilterEnabled(ReleaseRadarFilter.PHYSICAL, false)
        assertEquals(ReleaseRadarFilter.entries.toSet() - ReleaseRadarFilter.PHYSICAL, repo.enabledFilters.first())
        repo.setFilterEnabled(ReleaseRadarFilter.PHYSICAL, true)
        assertEquals(ReleaseRadarFilter.entries.toSet(), repo.enabledFilters.first())
    }

    @Test fun libraryViewPreferencesArePerLibrary() = runTest {
        val prefs = LibraryViewPreferences.inMemory(MemoryPreferences())
        assertEquals(LibraryLayout.GRID, prefs.options(LibraryKind.MOVIES).first().layout)
        prefs.setLayout(LibraryKind.MOVIES, LibraryLayout.LIST)
        prefs.setSort(LibraryKind.TV_SHOWS, "PROGRESS")
        assertEquals(LibraryLayout.LIST, prefs.options(LibraryKind.MOVIES).first().layout)
        assertEquals(LibraryLayout.GRID, prefs.options(LibraryKind.TV_SHOWS).first().layout)
        assertEquals("PROGRESS", prefs.options(LibraryKind.TV_SHOWS).first().sortName)
        assertNull(prefs.options(LibraryKind.MOVIES).first().sortName)
    }

    @Test fun parsesHistoryIdentityAndEpisodeFiles() {
        val history = ArrLibraryJson.history(JsonParser.parseString(
            """{"id":3,"seriesId":7,"episodeId":11,"eventType":"downloadFolderImported","sourceTitle":"S","downloadId":"abc","data":{"fileId":"81","client":null}}"""
        ).asJsonObject)!!
        assertEquals(7, history.seriesId)
        assertEquals("81", history.data["fileId"])
        assertTrue(history.data.containsKey("client"))
        assertNull(history.data["client"])

        val identity = ArrLibraryJson.identity(JsonParser.parseString("""{"id":81,"movieId":9}""").asJsonObject)!!
        assertEquals(9, identity.movieId)
        assertNull(identity.seriesId)

        val file = ArrLibraryJson.episodeFile(JsonParser.parseString(
            """{"id":4,"seriesId":7,"seasonNumber":2,"relativePath":"Season 2/S02E01.mkv","size":1024,
               "quality":{"quality":{"name":"HDTV-1080p","resolution":1080}},"mediaInfo":{"videoCodec":"x265"}}"""
        ).asJsonObject)!!
        assertEquals("S02E01.mkv", file.fileName)
        assertEquals(1080, file.qualityResolution)
        assertEquals("x265", file.videoCodec)

        val body = ArrLibraryJson.editorBody("movieIds", listOf(3, 1, 3), mapOf("monitored" to true, "qualityProfileId" to null))
        assertEquals("""{"movieIds":[1,3],"monitored":true}""", body.toString())
    }
}
