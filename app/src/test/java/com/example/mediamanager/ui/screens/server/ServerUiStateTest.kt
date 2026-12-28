package com.example.mediamanager.ui.screens.server

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.local.datastore.UnraidPreferencesStore
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.UnraidContainerState
import com.example.mediamanager.domain.model.UnraidDetailSnapshot
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidOverview
import com.example.mediamanager.domain.model.UnraidSection
import com.example.mediamanager.domain.model.UnraidVm
import com.example.mediamanager.domain.model.UnraidVmState
import com.example.mediamanager.domain.model.UnraidIdentity
import com.example.mediamanager.testutil.MemoryPreferences
import com.example.mediamanager.testutil.fakeRepository
import com.example.mediamanager.testutil.testSettingsDataStore
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ServerUiStateTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private fun container(id: String, name: String, running: Boolean = true) = UnraidDockerContainer(
        id = id,
        name = "/$name",
        image = "img/$name:latest",
        state = if (running) UnraidContainerState.RUNNING else UnraidContainerState.STOPPED,
        status = if (running) "Up 2 hours" else "Exited",
        autoStart = true
    )

    private fun emptyOverview() = UnraidOverview(
        system = UnraidSection(),
        metrics = UnraidSection(),
        storage = UnraidSection(),
        containers = UnraidSection()
    )

    @Test fun containerGroupsSortsAllConsistentlyAndCountsRunning() {
        val containers = listOf(
            container("3", "zeta", running = false),
            container("1", "sonarr", running = true),
            container("2", "alpha", running = true),
            container("4", "radarr", running = false)
        )
        val groups = ContainerGroups.from(containers)
        assertEquals(listOf("alpha", "radarr", "sonarr", "zeta"), groups.all.map { it.displayName })
        assertEquals(listOf("radarr", "sonarr"), groups.mediaStack.map { it.displayName })
        assertEquals(listOf("alpha", "zeta"), groups.other.map { it.displayName })
        assertEquals(2, groups.runningCount)
    }

    @Test fun serverHealthRetryPassesForceRefreshTrue() = runTest {
        val settingsStore = testSettingsDataStore()
        settingsStore.updateAllSettings(ApiSettings(unraidUrl = "http://unraid", unraidApiKey = "key"))
        val prefsStore = UnraidPreferencesStore(MemoryPreferences())
        val forceCalls = mutableListOf<Boolean>()
        var failFirst = true
        val repo = fakeRepository<UnraidRepository> { name, args ->
            when (name) {
                "fetchOverview" -> {
                    forceCalls += args[0] as Boolean
                    if (failFirst) {
                        failFirst = false
                        Resource.Error<UnraidOverview>("Offline")
                    } else {
                        Resource.Success(emptyOverview())
                    }
                }
                else -> error(name)
            }
        }
        val vm = ServerHealthViewModel(settingsStore, repo, prefsStore)
        val store = ViewModelStore().also { it.put("health", vm) }
        try {
            runCurrent()
            vm.onVisible()
            runCurrent()
            assertTrue(vm.summary.value.hasError)
            vm.retry()
            runCurrent()
            assertTrue("retry() must invoke fetchOverview with forceRefresh = true", forceCalls.last())
        } finally { store.clear() }
    }

    @Test fun serverViewModelBackgroundPollingDoesNotToggleManualRefreshing() = runTest {
        val settingsStore = testSettingsDataStore()
        settingsStore.updateAllSettings(ApiSettings(unraidUrl = "http://unraid", unraidApiKey = "key"))
        val prefsStore = UnraidPreferencesStore(MemoryPreferences())
        var detailReads = 0
        val snapshot = UnraidDetailSnapshot(
            overview = emptyOverview(),
            disks = UnraidSection(),
            containers = UnraidSection(value = listOf(container("2", "zeta"), container("1", "alpha"))),
            vms = UnraidSection(),
            parity = UnraidSection(),
            capabilities = UnraidCapabilities()
        )
        val repo = fakeRepository<UnraidRepository> { name, _ ->
            when (name) {
                "fetchDetails" -> {
                    detailReads++
                    Resource.Success(snapshot)
                }
                else -> error(name)
            }
        }
        val vm = ServerViewModel(settingsStore, repo, prefsStore)
        val store = ViewModelStore().also { it.put("server", vm) }
        try {
            runCurrent()
            assertEquals(0, detailReads)
            vm.onScreenActive()
            runCurrent()
            assertEquals(listOf("alpha", "zeta"), vm.uiState.value.containerGroups.all.map { it.displayName })
            assertFalse(vm.uiState.value.isManualRefreshing)
            assertEquals(1, detailReads)
            advanceTimeBy(10_001)
            runCurrent()
            assertEquals(2, detailReads)
            assertFalse(vm.uiState.value.isManualRefreshing)
            vm.onScreenInactive()
            advanceTimeBy(31_000)
            runCurrent()
            assertEquals(2, detailReads)
        } finally { store.clear() }
    }

    @Test fun forceStopRequiresAnUnchangedCurrentMachineAndPermission() {
        val vm = UnraidVm("id", "Linux", "uuid", UnraidVmState.RUNNING)
        val snapshot = UnraidDetailSnapshot(
            emptyOverview(), UnraidSection(), UnraidSection(value = emptyList()),
            UnraidSection(value = listOf(vm)), UnraidSection(), UnraidCapabilities()
        )
        val pending = ServerUiState(snapshot = snapshot, pendingForceStop = vm)
        assertTrue(pending.canForceStop(vm))
        assertEquals(vm, pending.updatedWith(snapshot).pendingForceStop)
        val denied = UnraidCapabilities(identity = UnraidIdentity(listOf("VIEWER"), emptyList()))
        listOf(
            snapshot.copy(capabilities = denied),
            snapshot.copy(vms = UnraidSection(value = emptyList())),
            snapshot.copy(vms = UnraidSection(value = listOf(vm.copy(name = "New machine")))),
            snapshot.copy(vms = UnraidSection(value = listOf(vm.copy(state = UnraidVmState.STOPPED)))),
            snapshot.copy(vms = UnraidSection(value = listOf(vm), error = "Unavailable"))
        ).forEach { changed ->
            val state = pending.updatedWith(changed)
            assertFalse(state.canForceStop(vm))
            assertEquals(null, state.pendingForceStop)
        }
    }

    @Test fun diagnosticsDismissOnlyAfterRemovalIsConfirmed() {
        val selected = container("id", "Plex")
        val snapshot = UnraidDetailSnapshot(
            emptyOverview(), UnraidSection(), UnraidSection(value = listOf(selected)),
            UnraidSection(value = emptyList()), UnraidSection(), UnraidCapabilities()
        )
        val visible = ServerUiState(snapshot = snapshot, selectedContainer = selected)
        val failed = visible.updatedWith(snapshot.copy(containers = UnraidSection(error = "Offline")))
        assertFalse(failed.containerStateAvailable)
        assertEquals(selected, failed.selectedContainer)
        val removed = failed.updatedWith(snapshot.copy(containers = UnraidSection(value = emptyList())))
        assertEquals(null, removed.selectedContainer)
    }
}
