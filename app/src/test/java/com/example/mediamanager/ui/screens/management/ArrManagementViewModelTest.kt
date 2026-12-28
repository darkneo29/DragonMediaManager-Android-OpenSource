package com.example.mediamanager.ui.screens.management

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.suspendAnswer
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ArrManagementViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun importSelectedGuardsEmptySelectionAndDoubleTaps() = runTest {
        var importCalls = 0
        val gate = CompletableDeferred<Resource<Boolean>>()
        val radarr = fakeRepository<RadarrRepository> { name, args ->
            when (name) {
                "getCollections" -> Resource.Success(emptyList<RadarrCollection>())
                "getIndexers" -> Resource.Success(emptyList<ArrServiceConfig>())
                "getDownloadClients" -> Resource.Success(emptyList<ArrServiceConfig>())
                "importManually" -> suspendAnswer(args) {
                    importCalls++
                    gate.await()
                }
                else -> error(name)
            }
        }
        val sonarr = fakeRepository<SonarrRepository> { _, _ -> Resource.Success(emptyList<ArrServiceConfig>()) }
        val settings = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getCurrentSettings" -> ApiSettings(radarrUrl = "http://radarr", radarrApiKey = "key")
                else -> error(name)
            }
        }
        val vm = ArrManagementViewModel(radarr, sonarr, settings)
        val store = ViewModelStore().also { it.put("arr", vm) }
        try {
            runCurrent()
            // Empty selection should not call repository.
            vm.importSelected()
            runCurrent()
            assertEquals(0, importCalls)
            assertFalse(vm.uiState.value.isWorking)

            vm.toggleImport("/downloads/movie.mkv")
            vm.importSelected()
            assertTrue(vm.uiState.value.isWorking)
            // Second tap while working must be ignored.
            vm.importSelected()
            runCurrent()
            assertEquals(1, importCalls)

            gate.complete(Resource.Success(true))
            runCurrent()
            assertFalse(vm.uiState.value.isWorking)
            assertEquals("Import queued", vm.uiState.value.message)
        } finally { store.clear() }
    }
}
