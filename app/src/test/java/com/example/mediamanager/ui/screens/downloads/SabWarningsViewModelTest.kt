package com.example.mediamanager.ui.screens.downloads

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.model.SabWarning
import com.example.mediamanager.testutil.fakeRepository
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
class SabWarningsViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun loadsAfterSettingsEmitConfiguredAndClearsWithToastMessage() = runTest {
        val settingsFlow = MutableStateFlow(ApiSettings(sabnzbdUrl = "http://sab", sabnzbdApiKey = "key"))
        val settingsRepo = fakeRepository<SettingsRepository> { name, _ ->
            when (name) {
                "getSettings" -> settingsFlow
                else -> error(name)
            }
        }
        val warning = SabWarning(type = "WARNING", text = "Disk almost full", time = 1_700_000_000L)
        val sabRepo = fakeRepository<SabnzbdRepository> { name, _ ->
            when (name) {
                "getWarnings" -> Resource.Success(listOf(warning))
                "clearWarnings" -> Resource.Success(true)
                else -> error(name)
            }
        }
        val vm = SabWarningsViewModel(sabRepo, settingsRepo)
        val store = ViewModelStore().also { it.put("sabw", vm) }
        try {
            // Before settings collect, isConfigured is false.
            assertFalse(vm.uiState.value.isConfigured)
            runCurrent()
            assertTrue(vm.uiState.value.isConfigured)
            vm.load()
            runCurrent()
            assertEquals(listOf(warning), vm.uiState.value.warnings)

            vm.clearAll()
            runCurrent()
            assertTrue(vm.uiState.value.warnings.isEmpty())
            assertEquals("Warnings cleared successfully.", vm.uiState.value.message)
            assertFalse(vm.uiState.value.messageIsError)
        } finally { store.clear() }
    }
}
