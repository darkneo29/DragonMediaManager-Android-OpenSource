package com.example.mediamanager.ui.addmedia

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.suspendAnswer
import com.example.mediamanager.ui.screens.discovery.DiscoverViewModel
import com.example.mediamanager.ui.screens.radarr.AddMovieViewModel
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddMovieViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private val settings = ApiSettings(radarrUrl = "http://r", radarrApiKey = "k", tmdbToken = "t")

    private fun settingsRepo() = fakeRepository<SettingsRepository> { name, args ->
        suspendAnswer(args) {
            when (name) {
                "getCurrentSettings" -> settings
                else -> Unit
            }
        }
    }

    @Test fun debouncesTypingAndMergesTmdbOnlyResults() = runTest {
        val searches = mutableListOf<String>()
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            suspendAnswer(args) {
                when (name) {
                    "searchMovies" -> { searches += args[0] as String; Resource.Success(listOf(testMovie(1))) }
                    "getQualityProfiles" -> Resource.Success(listOf(QualityProfile(1, "HD")))
                    "getRootFolders" -> Resource.Success(listOf(RootFolder(1, "/movies", 0)))
                    "getTags" -> Resource.Success(emptyList<MediaTag>())
                    else -> error("unexpected $name")
                }
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { name, args ->
            suspendAnswer(args) {
                when (name) {
                    "searchMovies" -> Resource.Success(listOf(testTmdbMovie(1), testTmdbMovie(2)))
                    else -> error("unexpected $name")
                }
            }
        }
        val vm = AddMovieViewModel(radarr, settingsRepo(), tmdb, SavedStateHandle())
        val store = ViewModelStore().also { it.put("vm", vm) }
        try {
            runCurrent()
            vm.onSearchQueryChange("Al")
            advanceTimeBy(200)
            vm.onSearchQueryChange("Alien")
            advanceTimeBy(ADD_SEARCH_DEBOUNCE_MS - 1)
            runCurrent()
            assertTrue(searches.isEmpty())
            advanceTimeBy(2)
            advanceUntilIdle()
            assertEquals(listOf("Alien"), searches)
            val state = vm.uiState.value
            assertEquals(listOf(1), state.searchResults.map { it.tmdbId })
            assertEquals(listOf(2), state.tmdbResults.map { it.id })
            assertTrue(vm.optionsState.value.canAdd)
        } finally { store.clear() }
    }

    @Test fun addDisabledOnConnectionFailureAndRetryForcesRefresh() = runTest {
        val forceFlags = mutableListOf<Boolean>()
        var online = false
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            suspendAnswer(args) {
                when (name) {
                    "getQualityProfiles" -> {
                        forceFlags += args[0] as Boolean
                        if (online) Resource.Success(listOf(QualityProfile(1, "HD")))
                        else Resource.Error("Failed to fetch quality profiles: failed to connect to /10.0.0.2")
                    }
                    "getRootFolders" -> Resource.Success(listOf(RootFolder(1, "/movies", 0)))
                    "getTags" -> Resource.Success(emptyList<MediaTag>())
                    else -> error("unexpected $name")
                }
            }
        }
        val tmdb = fakeRepository<TmdbRepository> { name, _ -> error("unexpected $name") }
        val vm = AddMovieViewModel(radarr, settingsRepo(), tmdb, SavedStateHandle())
        val store = ViewModelStore().also { it.put("vm", vm) }
        try {
            advanceUntilIdle()
            assertFalse(vm.optionsState.value.canAdd)
            assertEquals(
                "Cannot reach Radarr. Check your connection and that the server is running, then retry.",
                vm.optionsState.value.errorMessage
            )
            vm.requestAdd(testMovie(5))
            assertNull(vm.uiState.value.pendingConfirmation)

            online = true
            vm.retryOptions()
            advanceUntilIdle()
            assertEquals(listOf(false, true), forceFlags)
            assertTrue(vm.optionsState.value.canAdd)
        } finally { store.clear() }
    }

    @Test fun discoverSearchDebouncesAt350ms() = runTest {
        var searches = 0
        val tmdb = fakeRepository<TmdbRepository> { name, args ->
            suspendAnswer(args) {
                when (name) {
                    "getMovieList", "getTVShowList" -> Resource.Success(emptyList<Any>())
                    "searchMovies" -> { searches++; Resource.Success(listOf(testTmdbMovie(3))) }
                    "searchTVShows" -> Resource.Success(listOf(testTmdbShow(4, "Dark", 2017)))
                    else -> error("unexpected $name")
                }
            }
        }
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            suspendAnswer(args) { if (name == "getMovies") Resource.Success(listOf(testMovie(3, id = 8))) else error(name) }
        }
        val sonarr = fakeRepository<SonarrRepository> { name, _ -> error("unexpected $name") }
        val vm = DiscoverViewModel(tmdb, radarr, sonarr, settingsRepo())
        val store = ViewModelStore().also { it.put("vm", vm) }
        try {
            advanceUntilIdle()
            vm.onSearchQueryChange("Da")
            advanceTimeBy(300)
            vm.onSearchQueryChange("Dark")
            advanceTimeBy(DISCOVER_SEARCH_DEBOUNCE_MS - 1)
            runCurrent()
            assertEquals(0, searches)
            advanceUntilIdle()
            assertEquals(1, searches)
            val state = vm.uiState.value
            assertEquals(8, state.movieLibraryId(state.searchedMovies.single()))
            assertEquals(listOf(4), state.searchedShows.map { it.id })
        } finally { store.clear() }
    }
}
