package com.example.mediamanager.ui.screens.dashboard

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {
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

    @Test fun tmdbRefreshErrorPreservesPreviouslyLoadedLists() = runTest {
        val settingsStore = testSettingsDataStore()
        settingsStore.updateAllSettings(ApiSettings(tmdbToken = "token"))
        var fail = false
        val tmdb = fakeRepository<TmdbRepository> { name, _ ->
            when (name) {
                "getTrendingMovies" -> if (fail) Resource.Error("Offline") else Resource.Success(listOf(sampleMovie(1, "Dune")))
                "getTrendingTVShows" -> if (fail) Resource.Error("Offline") else Resource.Success(emptyList<TmdbTVShow>())
                "getUpcomingMovies" -> if (fail) Resource.Error("Offline") else Resource.Success(listOf(sampleMovie(2, "Arrival")))
                "getOnTheAirTVShows" -> if (fail) Resource.Error("Offline") else Resource.Success(emptyList<TmdbTVShow>())
                "getTVShowExternalIds" -> Resource.Success<Int?>(null)
                else -> error(name)
            }
        }
        val radarr = fakeRepository<RadarrRepository> { _, _ -> Resource.Success(emptyList<Movie>()) }
        val sonarr = fakeRepository<SonarrRepository> { _, _ -> Resource.Success(emptyList<Series>()) }
        val unraid = fakeRepository<UnraidRepository> { name, _ -> error(name) }

        val vm = DashboardViewModel(settingsStore, tmdb, radarr, sonarr, unraid)
        val store = ViewModelStore().also { it.put("dash", vm) }
        try {
            runCurrent()
            assertEquals(listOf(1), vm.uiState.value.trendingMovies.map { it.id })
            assertEquals(listOf(2), vm.uiState.value.upcomingMovies.map { it.id })

            fail = true
            vm.refresh()
            runCurrent()
            assertEquals(listOf(1), vm.uiState.value.trendingMovies.map { it.id })
            assertEquals(listOf(2), vm.uiState.value.upcomingMovies.map { it.id })
            assertEquals("Offline", vm.uiState.value.error)
        } finally { store.clear() }
    }
}
