package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.testutil.testSettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddMediaOptionsTest {
    private val profiles = listOf(QualityProfile(1, "Any"), QualityProfile(7, "HD-1080p"))
    private val folders = listOf(RootFolder(1, "/data/movies/", 0), RootFolder(2, "/data/uhd", 0))
    private val tags = listOf(MediaTag(1, "kids"), MediaTag(2, "4k"), MediaTag(3, "anime"))

    @Test fun moviePresetsMatchIos() {
        val base = MovieAddOptions(monitorMode = "movieAndCollection", searchForMovie = false)
        assertEquals("movieOnly" to true, base.applyPreset(AddBehaviorPreset.DOWNLOAD_NOW).let { it.monitorMode to it.searchForMovie })
        assertEquals("movieOnly" to false, base.applyPreset(AddBehaviorPreset.MONITOR_ONLY).let { it.monitorMode to it.searchForMovie })
        val addOnly = base.applyPreset(AddBehaviorPreset.ADD_ONLY)
        assertEquals("none" to false, addOnly.monitorMode to addOnly.searchForMovie)
        assertFalse(addOnly.monitored)
    }

    @Test fun seriesPresetsMatchIos() {
        val base = SeriesAddOptions(monitored = false, monitorMode = "pilot", searchForMissingEpisodes = false, searchForCutoffUnmetEpisodes = true)
        val download = base.applyPreset(AddBehaviorPreset.DOWNLOAD_NOW)
        assertTrue(download.monitored)
        assertEquals("all", download.monitorMode)
        assertTrue(download.searchForMissingEpisodes)
        assertTrue("Download Now leaves cutoff search untouched", download.searchForCutoffUnmetEpisodes)

        val monitorOnly = base.applyPreset(AddBehaviorPreset.MONITOR_ONLY)
        assertEquals(listOf(true, false, false), listOf(monitorOnly.monitored, monitorOnly.searchForMissingEpisodes, monitorOnly.searchForCutoffUnmetEpisodes))
        assertEquals("all", monitorOnly.monitorMode)

        val addOnly = base.applyPreset(AddBehaviorPreset.ADD_ONLY)
        assertEquals(listOf(false, false, false), listOf(addOnly.monitored, addOnly.searchForMissingEpisodes, addOnly.searchForCutoffUnmetEpisodes))
        assertEquals("none", addOnly.monitorMode)

        val future = base.applyFutureEpisodesPreset()
        assertTrue(future.monitored)
        assertEquals("future", future.monitorMode)
        assertFalse(future.searchForMissingEpisodes)
        assertFalse(future.searchForCutoffUnmetEpisodes)
    }

    @Test fun summaryShowsProfileFolderAndBehavior() {
        val options = MovieAddOptions(qualityProfileId = 7, rootFolderPath = "/data/movies/", searchForMovie = true)
        assertEquals("HD-1080p · movies · Search now", options.summary(profiles))
        assertEquals("HD-1080p · movies · Movie Only", options.copy(searchForMovie = false).summary(profiles))
        assertEquals("Profile · Folder · None", MovieAddOptions(monitorMode = "none", searchForMovie = false).summary(emptyList()))
        val series = SeriesAddOptions(qualityProfileId = 1, rootFolderPath = "/tv", monitorMode = "future", searchForMissingEpisodes = false)
        assertEquals("Any · tv · Future Episodes", series.summary(profiles))
    }

    @Test fun fromDefaultsResolvesAgainstServerOptions() {
        val defaults = MovieAddDefaults(
            qualityProfileId = 99,
            rootFolderPath = "/gone",
            monitorMode = "bogus",
            minimumAvailability = "tba",
            searchForMovie = false,
            tagIds = listOf(2, 42)
        )
        val options = MovieAddOptions.fromDefaults(defaults, profiles, folders, tags)
        assertEquals(1, options.qualityProfileId)
        assertEquals("/data/movies/", options.rootFolderPath)
        assertEquals("movieOnly", options.monitorMode)
        assertEquals("released", options.minimumAvailability)
        assertFalse(options.searchForMovie)
        assertEquals(setOf(2), options.tagIds)

        val valid = MovieAddOptions.fromDefaults(defaults.copy(qualityProfileId = 7, rootFolderPath = "/data/uhd"), profiles, folders, tags)
        assertEquals(7, valid.qualityProfileId)
        assertEquals("/data/uhd", valid.rootFolderPath)
    }

    @Test fun unavailableTagsPreserveSavedSelection() {
        val options = SeriesAddOptions.fromDefaults(SeriesAddDefaults(tagIds = listOf(5, 6)), profiles, folders, tags = null)
        assertEquals(setOf(5, 6), options.tagIds)
    }

    @Test fun optionsRoundTripThroughDefaults() {
        val series = SeriesAddOptions(
            qualityProfileId = 7, rootFolderPath = "/data/uhd", seriesType = "anime", monitorMode = "lastSeason",
            monitorNewItems = "none", monitored = false, seasonFolder = false, searchForMissingEpisodes = false,
            searchForCutoffUnmetEpisodes = true, tagIds = setOf(3, 1)
        )
        assertEquals(series, SeriesAddOptions.fromDefaults(series.toDefaults(), profiles, folders, tags))
        assertEquals(listOf(1, 3), series.toDefaults().tagIds)
    }

    @Test fun tagSummaryAndFolderName() {
        assertEquals("None", tagSummary(emptySet(), tags))
        assertEquals("kids, 4k", tagSummary(setOf(1, 2), tags))
        assertEquals("3 Tags", tagSummary(setOf(1, 2, 3), tags))
        assertEquals("movies", "/data/movies/".folderName())
        assertEquals("TV", "D:\\Media\\TV".folderName())
    }

    @Test fun extendedDefaultsPersistInJsonAndDataStore() = runTest {
        val settings = ApiSettings(
            movieAddDefaults = MovieAddDefaults(qualityProfileId = 3, tagIds = listOf(4, 9)),
            seriesAddDefaults = SeriesAddDefaults(monitored = false, tagIds = listOf(2))
        )
        val restored = ApiSettings.fromJson(settings.toJson())
        assertEquals(settings.movieAddDefaults, restored?.movieAddDefaults)
        assertEquals(settings.seriesAddDefaults, restored?.seriesAddDefaults)

        val store = testSettingsDataStore()
        store.updateMovieAddDefaults(settings.movieAddDefaults)
        store.updateSeriesAddDefaults(settings.seriesAddDefaults)
        val read = store.apiSettings.first()
        assertEquals(listOf(4, 9), read.movieAddDefaults.tagIds)
        assertFalse(read.seriesAddDefaults.monitored)
        assertEquals(listOf(2), read.seriesAddDefaults.tagIds)
    }
}
