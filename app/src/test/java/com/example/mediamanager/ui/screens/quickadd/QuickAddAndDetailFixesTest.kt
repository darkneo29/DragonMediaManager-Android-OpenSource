package com.example.mediamanager.ui.screens.quickadd

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.suspendAnswer
import com.example.mediamanager.ui.screens.adddefaults.AddDefaultsViewModel
import com.example.mediamanager.ui.screens.library.ReleaseSearchController
import com.example.mediamanager.ui.screens.radarr.MovieDetailViewModel
import com.example.mediamanager.ui.screens.radarr.RadarrCollectionsViewModel
import com.example.mediamanager.ui.screens.sonarr.SeriesDetailViewModel
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddAndDetailFixesTest {

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleMovie(id: Int, tmdbId: Int = id * 10) = Movie(
        id = id,
        title = "Movie $id",
        originalTitle = "Movie $id",
        status = "released",
        overview = "Overview",
        year = 2024,
        posterUrl = null,
        fanartUrl = null,
        hasFile = false,
        monitored = true,
        path = "/movies/Movie$id",
        qualityProfileId = 1,
        tmdbId = tmdbId,
        imdbId = null,
        runtime = 120,
        sizeOnDisk = 0,
        studio = "",
        genres = emptyList(),
        digitalRelease = null,
        physicalRelease = null,
        inCinemas = null
    )

    private fun sampleSeries(id: Int) = Series(
        id = id,
        title = "Series $id",
        status = "continuing",
        overview = "Overview",
        network = "HBO",
        year = 2024,
        posterUrl = null,
        bannerUrl = null,
        seasons = emptyList(),
        monitored = true,
        path = "/tv/Series$id",
        qualityProfileId = 1,
        tvdbId = id * 10,
        episodeCount = 10,
        episodeFileCount = 0,
        sizeOnDisk = 0,
        nextAiring = null,
        firstAired = null
    )

    @Test
    fun quickAddMovieTracksTmdbIdConsumesAddedAndRejectsInvalidId() = runTest {
        val settings = MutableStateFlow(ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key"))
        var returnInvalidId = false
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            when (name) {
                "getQualityProfiles" -> Resource.Success(listOf(QualityProfile(1, "HD-1080p")))
                "getRootFolders" -> Resource.Success(listOf(RootFolder(1, "/movies", 100L)))
                "getTags" -> Resource.Success(emptyList<Any>())
                "searchMovies" -> {
                    val q = args[0] as String
                    val tmdb = q.removePrefix("tmdb:").toInt()
                    Resource.Success(listOf(sampleMovie(id = 0, tmdbId = tmdb)))
                }
                "addMovie" -> {
                    val id = if (returnInvalidId) 0 else 42
                    Resource.Success(sampleMovie(id = id, tmdbId = args[1] as Int))
                }
                else -> error(name)
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { name, _ ->
            when (name) {
                "getMovieTrailerUrl" -> Resource.Success(null)
                else -> error(name)
            }
        }
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getSettings" -> settings
                "getCurrentSettings" -> settings.value
                "updateMovieAddDefaults" -> Unit
                else -> error(name)
            }
        }

        val store = ViewModelStore()
        try {
            val vm = QuickAddMovieViewModel(radarr, tmdb, settingsRepo)
            store.put("quickadd", vm)

            vm.start(100, QuickAddInfo(title = "Movie A", overview = "Desc", posterUrl = "http://img"))
            runCurrent()
            assertEquals(100, vm.uiState.value.tmdbId)

            vm.add()
            runCurrent()
            assertTrue(vm.uiState.value.isSuccess)
            assertEquals(42, vm.uiState.value.addedLibraryId)

            vm.consumeAdded()
            assertNull(vm.uiState.value.addedLibraryId)

            // Reusing VM with an invalid ID (0) from server must fail instead of defaulting to 0
            returnInvalidId = true
            vm.start(200, QuickAddInfo(title = "Movie B", overview = "Desc", posterUrl = "http://img"))
            runCurrent()
            assertEquals(200, vm.uiState.value.tmdbId)
            assertNull(vm.uiState.value.addedLibraryId)

            vm.add()
            runCurrent()
            assertFalse(vm.uiState.value.isSuccess)
            assertNull(vm.uiState.value.addedLibraryId)
            assertNotNull(vm.uiState.value.errorMessage)
        } finally {
            store.clear()
        }
    }

    @Test
    fun movieDetailResetsIsDeletedSynchronouslyAndDismissesReleaseSearchOnSwitch() = runTest {
        val settings = MutableStateFlow(ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key"))
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            when (name) {
                "getQualityProfiles" -> Resource.Success(listOf(QualityProfile(1, "HD")))
                "getRootFolders" -> Resource.Success(listOf(RootFolder(1, "/movies", 100L)))
                "getTags" -> Resource.Success(emptyList<Any>())
                "getMovieById" -> Resource.Success(sampleMovie(args[0] as Int))
                "getMovieFiles" -> Resource.Success(emptyList<Any>())
                "getMovieHistory" -> Resource.Success(emptyList<Any>())
                "deleteMovie" -> Resource.Success(Unit)
                "getReleasesForMovie" -> Resource.Success(emptyList<MovieRelease>())
                else -> error(name)
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { _, _ -> Resource.Success(null) }
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            check(name == "getSettings")
            settings
        }
        val bazarr = fakeRepository<BazarrRepository> { name, _ -> error(name) }
        val radar = fakeRepository<ReleaseRadarRepository> { name, _ ->
            when (name) {
                "getFollowedMovieIds" -> MutableStateFlow(emptySet<Int>())
                else -> error(name)
            }
        }

        val store = ViewModelStore()
        try {
            val vm = MovieDetailViewModel(radarr, tmdb, settingsRepo, bazarr, radar)
            store.put("movie-detail", vm)
            vm.loadMovie(1)
            runCurrent()
            assertEquals(1, vm.uiState.value.movie?.id)

            vm.openManualSearch()
            runCurrent()
            assertNotNull(vm.releaseSearch.state.value)

            vm.deleteMovie(deleteFiles = false)
            runCurrent()
            assertTrue(vm.uiState.value.isDeleted)

            // Switching to another movie synchronously clears isDeleted AND dismisses releaseSearch before runCurrent()
            vm.loadMovie(2)
            assertFalse(vm.uiState.value.isDeleted)
            assertNull(vm.releaseSearch.state.value)

            runCurrent()
            assertEquals(2, vm.uiState.value.movie?.id)
        } finally {
            store.clear()
        }
    }

    @Test
    fun seriesDetailResetsIsDeletedSynchronouslyAndConsumeDeletedClearsFlag() = runTest {
        val settings = MutableStateFlow(ApiSettings(sonarrUrl = "http://sonarr", sonarrApiKey = "key"))
        val sonarr = fakeRepository<SonarrRepository> { name, args ->
            when (name) {
                "getQualityProfiles" -> Resource.Success(listOf(QualityProfile(1, "HD")))
                "getRootFolders" -> Resource.Success(listOf(RootFolder(1, "/tv", 100L)))
                "getTags" -> Resource.Success(emptyList<Any>())
                "getSeriesById" -> Resource.Success(sampleSeries(args[0] as Int))
                "getAllEpisodes" -> Resource.Success(emptyList<Any>())
                "getEpisodeFiles" -> Resource.Success(emptyList<Any>())
                "deleteSeries" -> Resource.Success(Unit)
                else -> error(name)
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { _, _ -> Resource.Success(null) }
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            check(name == "getSettings")
            settings
        }
        val bazarr = fakeRepository<BazarrRepository> { name, _ -> error(name) }
        val radar = fakeRepository<ReleaseRadarRepository> { name, _ ->
            when (name) {
                "getFollowedSeriesIds" -> MutableStateFlow(emptySet<Int>())
                else -> error(name)
            }
        }

        val store = ViewModelStore()
        try {
            val vm = SeriesDetailViewModel(sonarr, tmdb, settingsRepo, bazarr, radar)
            store.put("series-detail", vm)
            vm.loadSeries(10)
            runCurrent()
            vm.deleteSeries(deleteFiles = false)
            runCurrent()
            assertTrue(vm.uiState.value.isDeleted)

            vm.consumeDeleted()
            assertFalse(vm.uiState.value.isDeleted)
        } finally {
            store.clear()
        }
    }

    @Test
    fun releaseSearchGrabCancelsInFlightReload() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val controller = ReleaseSearchController(scope)
        val reloadDeferred = CompletableDeferred<Resource<List<MovieRelease>>>()
        var reloadCancelled = false
        val release = MovieRelease(
            guid = "g1",
            quality = "1080p",
            title = "Release 1",
            size = 1000L,
            age = 1,
            indexer = "Idx",
            indexerId = 7,
            seeders = null,
            leechers = null,
            protocol = "usenet",
            rejected = false,
            rejections = emptyList(),
            customFormatScore = 0,
            releaseGroup = ""
        )

        var calls = 0
        controller.open(
            title = "Movie",
            load = {
                calls++
                if (calls == 1) {
                    Resource.Success(listOf(release))
                } else {
                    try {
                        reloadDeferred.await()
                    } finally {
                        reloadCancelled = true
                    }
                }
            },
            grab = { Resource.Success(Unit) }
        )
        controller.reload()
        assertTrue(controller.state.value!!.isLoading)
        controller.grab(release)
        assertTrue(reloadCancelled)
        assertNull(controller.state.value)
    }

    @Test
    fun addDefaultsDoesNotOverwriteSavedDefaultsWhenLoadFailed() = runTest {
        val settings = ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key")
        var writeCalls = 0
        val radarr = fakeRepository<RadarrRepository> { name, _ ->
            when (name) {
                "getQualityProfiles" -> Resource.Error<List<QualityProfile>>("Offline")
                "getRootFolders" -> Resource.Error<List<RootFolder>>("Offline")
                "getTags" -> Resource.Error<List<Any>>("Offline")
                else -> error(name)
            }
        }
        val sonarr = fakeRepository<SonarrRepository> { name, _ -> error(name) }
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getCurrentSettings" -> settings
                "updateMovieAddDefaults" -> {
                    writeCalls++
                    Unit
                }
                else -> error(name)
            }
        }

        val store = ViewModelStore()
        try {
            val vm = AddDefaultsViewModel(radarr, sonarr, settingsRepo)
            store.put("add-defaults", vm)
            runCurrent()
            assertFalse(vm.movieOptions.value.canAdd)

            vm.save()
            runCurrent()
            assertEquals(0, writeCalls)
            assertTrue(vm.uiState.value.statusIsError)
        } finally {
            store.clear()
        }
    }

    @Test
    fun radarrCollectionsLoadClearsErrorAndCancelsPreviousLoad() = runTest {
        var calls = 0
        var firstCanceled = false
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            check(name == "getCollections")
            calls++
            when (calls) {
                1 -> Resource.Error<List<RadarrCollection>>("Network failed")
                2 -> suspendAnswer(args) {
                    try {
                        delay(1_000)
                        Resource.Error<List<RadarrCollection>>("Stale error")
                    } finally {
                        firstCanceled = true
                    }
                }
                else -> Resource.Success(
                    listOf(
                        RadarrCollection(
                            id = 1,
                            title = "Dune",
                            overview = "",
                            monitored = true,
                            searchOnAdd = true,
                            qualityProfileId = 1,
                            rootFolderPath = "/movies",
                            movieCount = 2,
                            missingMovies = 0
                        )
                    )
                )
            }
        }

        val store = ViewModelStore()
        try {
            val vm = RadarrCollectionsViewModel(radarr)
            store.put("collections", vm)
            runCurrent()
            assertEquals("Network failed", vm.uiState.value.error)

            vm.load()
            runCurrent()
            assertNull(vm.uiState.value.error)

            vm.load()
            advanceTimeBy(1_100)
            runCurrent()
            assertTrue(firstCanceled)
            assertNull(vm.uiState.value.error)
            assertEquals(1, vm.uiState.value.collections.size)
        } finally {
            store.clear()
        }
    }
}
