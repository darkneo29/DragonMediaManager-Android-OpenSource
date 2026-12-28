package com.example.mediamanager.ui.screens.discovery

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbMovieList
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun sampleMovie(id: Int, title: String) = TmdbMovie(
        id = id,
        title = title,
        overview = "",
        posterUrl = null,
        backdropUrl = null,
        releaseDate = "2025-01-01",
        year = 2025,
        voteAverage = 8.0
    )

    @Test fun configuringTmdbUpdatesDiscoverImmediately() = runTest {
        val settingsFlow = MutableStateFlow(ApiSettings())
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getSettings" -> settingsFlow
                "getCurrentSettings" -> settingsFlow.value
                else -> error(name)
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { name, _ ->
            when (name) {
                "getMovieList" -> Resource.Success(listOf(sampleMovie(1, "Arrival")))
                "getTVShowList" -> Resource.Success(emptyList<TmdbTVShow>())
                else -> error(name)
            }
        }
        val radarr = fakeRepository<RadarrRepository> { _, _ -> Resource.Success(emptyList<Movie>()) }
        val sonarr = fakeRepository<SonarrRepository> { _, _ -> Resource.Success(emptyList<Series>()) }

        val vm = DiscoverViewModel(tmdb, radarr, sonarr, settingsRepo)
        val store = ViewModelStore().also { it.put("discover", vm) }
        try {
            runCurrent()
            assertTrue(vm.uiState.value.isConfigLoaded)
            assertFalse(vm.uiState.value.isTmdbConfigured)

            settingsFlow.value = ApiSettings(tmdbToken = "valid-token")
            runCurrent()
            assertTrue(vm.uiState.value.isTmdbConfigured)
            assertTrue(vm.uiState.value.hasData)
            assertEquals(1, vm.uiState.value.movieSections[DiscoverMovieSection.TRENDING]?.size)
        } finally { store.clear() }
    }

    @Test fun searchMarksIsSearchingImmediatelyDuringDebounce() = runTest {
        val settingsFlow = MutableStateFlow(ApiSettings(tmdbToken = "token"))
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getSettings" -> settingsFlow
                "getCurrentSettings" -> settingsFlow.value
                else -> error(name)
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { name, _ ->
            when (name) {
                "getMovieList" -> Resource.Success(emptyList<TmdbMovie>())
                "getTVShowList" -> Resource.Success(emptyList<TmdbTVShow>())
                "searchMovies" -> Resource.Success(listOf(sampleMovie(42, "Dune")))
                "searchTVShows" -> Resource.Success(emptyList<TmdbTVShow>())
                else -> error(name)
            }
        }
        val radarr = fakeRepository<RadarrRepository> { _, _ -> Resource.Success(emptyList<Movie>()) }
        val sonarr = fakeRepository<SonarrRepository> { _, _ -> Resource.Success(emptyList<Series>()) }

        val vm = DiscoverViewModel(tmdb, radarr, sonarr, settingsRepo)
        val store = ViewModelStore().also { it.put("discover", vm) }
        try {
            runCurrent()
            vm.onSearchQueryChange("Dune")
            // Immediately true during the 350ms debounce so UI does not flash "No results".
            assertTrue(vm.uiState.value.isSearching)
            advanceTimeBy(400); runCurrent()
            assertFalse(vm.uiState.value.isSearching)
            assertEquals(listOf(42), vm.uiState.value.searchedMovies.map { it.id })
        } finally { store.clear() }
    }

    @Test fun partialFailurePreservesExistingMovieSections() = runTest {
        val settingsFlow = MutableStateFlow(ApiSettings(tmdbToken = "token"))
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getSettings" -> settingsFlow
                "getCurrentSettings" -> settingsFlow.value
                else -> error(name)
            }
        }
        var failTrending = false
        val tmdb = fakeRepository<TmdbRepository> { name, args ->
            when (name) {
                "getMovieList" -> {
                    val list = args[0] as TmdbMovieList
                    if (failTrending && list == TmdbMovieList.TRENDING) {
                        Resource.Error<List<TmdbMovie>>("Timeout")
                    } else {
                        Resource.Success(listOf(sampleMovie(list.ordinal + 1, list.name)))
                    }
                }
                "getTVShowList" -> Resource.Success(emptyList<TmdbTVShow>())
                else -> error(name)
            }
        }
        val radarr = fakeRepository<RadarrRepository> { _, _ -> Resource.Success(emptyList<Movie>()) }
        val sonarr = fakeRepository<SonarrRepository> { _, _ -> Resource.Success(emptyList<Series>()) }

        val vm = DiscoverViewModel(tmdb, radarr, sonarr, settingsRepo)
        val store = ViewModelStore().also { it.put("discover", vm) }
        try {
            runCurrent()
            assertEquals(1, vm.uiState.value.movieSections[DiscoverMovieSection.TRENDING]?.size)
            failTrending = true
            vm.refresh(forceRefresh = true)
            runCurrent()
            // Trending should still retain its previously loaded movies even though it failed this time.
            assertEquals(1, vm.uiState.value.movieSections[DiscoverMovieSection.TRENDING]?.size)
        } finally { store.clear() }
    }
}
