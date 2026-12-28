package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.viewPrefs
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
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
class RadarrSelectionTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun movie(id: Int) = Movie(
        id = id, title = "M$id", originalTitle = "M$id", status = "released", overview = "", year = 2000,
        posterUrl = null, fanartUrl = null, hasFile = false, monitored = true, path = "", qualityProfileId = 1,
        tmdbId = id, imdbId = null, runtime = 0, sizeOnDisk = 0, studio = "", genres = emptyList(),
        digitalRelease = null, physicalRelease = null, inCinemas = null
    )

    @Test fun longPressSelectsAndBulkMonitorUsesEditor() = runTest {
        val settings = MutableStateFlow(ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key"))
        val edited = mutableListOf<Any?>()
        val repository = fakeRepository<SettingsRepository> { _, _ -> settings }
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            when (name) {
                "getMovies" -> Resource.Success(listOf(movie(1), movie(2), movie(3)))
                "getQualityProfiles" -> Resource.Success(listOf(QualityProfile(4, "HD")))
                "editMovies" -> { edited += args[0]; edited += args[1]; Resource.Success(Unit) }
                "getQueueItems" -> Resource.Success(
                    listOf(ArrQueueItem(1, "Radarr", "t", "downloading", "ok", 100, 25, "", movieId = 2))
                )
                else -> error(name)
            }
        }
        val bazarr = fakeRepository<BazarrRepository> { name, _ -> error(name) }
        val store = ViewModelStore()
        try {
            val vm = RadarrViewModel(radarr, repository, bazarr, viewPrefs())
            store.put("movies", vm)
            runCurrent()
            vm.startSelection(2)
            vm.toggleSelected(3)
            vm.toggleSelected(2)
            vm.toggleSelected(1)
            runCurrent()
            assertTrue(vm.uiState.value.selectionMode)
            assertEquals(setOf(1, 3), vm.uiState.value.selectedIds)
            assertEquals(listOf("HD"), vm.uiState.value.qualityProfiles.map { it.name })

            vm.bulkSetMonitored(false)
            runCurrent()
            assertEquals(setOf(1, 3), (edited[0] as List<*>).toSet())
            assertEquals(false, edited[1])
            assertFalse(vm.uiState.value.selectionMode)
            assertEquals("Monitoring disabled", vm.uiState.value.actionMessage)

            vm.refreshDownloadProgress()
            assertEquals(mapOf(2 to 75f), vm.uiState.value.downloadProgress)

            vm.setLayout(LibraryLayout.LIST)
            vm.setSort(MovieLibrarySort.YEAR)
            runCurrent()
            assertEquals(LibraryLayout.LIST, vm.uiState.value.layout)
            assertEquals(MovieLibrarySort.YEAR, vm.uiState.value.sort)
        } finally {
            store.clear()
        }
    }
}
