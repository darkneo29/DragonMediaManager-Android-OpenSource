package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.*
import com.example.mediamanager.testutil.*
import com.example.mediamanager.util.Resource
import com.example.mediamanager.ui.screens.sonarr.SonarrViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRefreshTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun unrelatedSettingsDoNotReloadEitherLibrary() = runTest {
        val settings = MutableStateFlow(ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key",
            sonarrUrl = "http://sonarr", sonarrApiKey = "key"))
        var movieReads = 0
        var seriesReads = 0
        val repository = fakeRepository<SettingsRepository> { name, _ ->
            check(name == "getSettings"); settings
        }
        val radarr = fakeRepository<RadarrRepository> { name, _ ->
            check(name == "getMovies"); movieReads++; Resource.Success(emptyList<Any>())
        }
        val sonarr = fakeRepository<SonarrRepository> { name, _ ->
            check(name == "getSeries"); seriesReads++; Resource.Success(emptyList<Any>())
        }
        val bazarr = fakeRepository<BazarrRepository> { name, _ -> error(name) }
        val store = ViewModelStore()
        try {
            store.put("movies", RadarrViewModel(radarr, repository, bazarr, viewPrefs()))
            store.put("series", SonarrViewModel(sonarr, repository, bazarr, viewPrefs()))
            runCurrent()
            settings.value = settings.value.copy(radarrConnected = true, alertsEnabled = true)
            runCurrent()
            assertEquals(1, movieReads)
            assertEquals(1, seriesReads)
        } finally { store.clear() }
    }

    @Test fun replacingRequestCancelsOldResponseAndClearingSettingsStopsLoading() = runTest {
        val settings = MutableStateFlow(ApiSettings(radarrUrl = "http://old", radarrApiKey = "key"))
        var calls = 0
        var canceled = false
        val repository = fakeRepository<SettingsRepository> { _, _ -> settings }
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            check(name == "getMovies")
            calls++
            if (calls == 1) suspendAnswer(args) {
                try { delay(1_000); Resource.Error<List<Any>>("Old server failure") }
                finally { canceled = true }
            } else Resource.Success(emptyList<Any>())
        }
        val bazarr = fakeRepository<BazarrRepository> { name, _ -> error(name) }
        val store = ViewModelStore()
        try {
            val vm = RadarrViewModel(radarr, repository, bazarr, viewPrefs())
            store.put("movies", vm)
            runCurrent()
            settings.value = settings.value.copy(radarrUrl = "http://new")
            runCurrent()
            advanceTimeBy(1_100)
            runCurrent()
            assertTrue(canceled)
            assertNull(vm.uiState.value.error)
            assertFalse(vm.uiState.value.isLoading)
            settings.value = ApiSettings()
            runCurrent()
            assertFalse(vm.uiState.value.isConfigured)
            assertTrue(vm.uiState.value.movies.isEmpty())
        } finally { store.clear() }
    }
}
