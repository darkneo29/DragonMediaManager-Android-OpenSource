package com.example.mediamanager.ui.screens.downloads

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.*
import com.example.mediamanager.domain.model.*
import com.example.mediamanager.testutil.*
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsRefreshTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun frequentPollingSkipsHistoryAndStopsWhenScreenIsInactive() = runTest {
        var queueReads = 0
        var historyReads = 0
        val sab = fakeRepository<SabnzbdRepository> { name, _ ->
            when (name) {
                "getQueue" -> { queueReads++; Resource.Success(QueueStatus(false, "", "", "", emptyList())) }
                "getHistory" -> { historyReads++; Resource.Success(emptyList<HistoryItem>()) }
                else -> error(name)
            }
        }
        val (store, vm) = createViewModel(sab)
        try {
            runCurrent()
            vm.onScreenActive()
            runCurrent()
            // Lazy loading: Active tab does not eagerly fetch History until selected.
            assertEquals(0, historyReads)
            assertTrue(vm.uiState.value.hasLoaded)
            assertTrue(vm.uiState.value.isLive)
            advanceTimeBy(20_001); runCurrent()
            assertTrue(queueReads > 1)
            assertEquals(0, historyReads)
            vm.selectSegment(DownloadsSegment.HISTORY)
            runCurrent()
            assertEquals(1, historyReads)
            vm.selectSegment(DownloadsSegment.ACTIVE)
            runCurrent()
            vm.onScreenInactive()
            assertFalse(vm.uiState.value.isLive)
            val stoppedAt = queueReads
            advanceTimeBy(60_000); runCurrent()
            assertEquals(stoppedAt, queueReads)
        } finally { store.clear() }
    }

    @Test fun silentBackgroundPollingDoesNotFlickerLoadingOrEmitUnchangedState() = runTest {
        var queueReads = 0
        val sab = fakeRepository<SabnzbdRepository> { name, _ ->
            when (name) {
                "getQueue" -> { queueReads++; Resource.Success(QueueStatus(false, "0 KB/s", "0 B", "0:00", emptyList())) }
                "getHistory" -> Resource.Success(emptyList<HistoryItem>())
                else -> error(name)
            }
        }
        val (store, vm) = createViewModel(sab)
        val emissionsAfterInitial = mutableListOf<DownloadsUiState>()
        try {
            runCurrent()
            vm.onScreenActive()
            runCurrent()
            val collector = launch {
                vm.uiState.collect { emissionsAfterInitial += it }
            }
            runCurrent()
            emissionsAfterInitial.clear()
            advanceTimeBy(15_001); runCurrent()
            collector.cancel()
            assertTrue(queueReads >= 3)
            assertTrue("Unchanged background polls should emit no state updates", emissionsAfterInitial.isEmpty())
            assertFalse(vm.uiState.value.isLoadingQueue)
        } finally { store.clear() }
    }

    @Test fun pollingOnlyRunsOnActiveSegmentWhileAppIsInForeground() = runTest {
        var queueReads = 0
        val sab = fakeRepository<SabnzbdRepository> { name, _ ->
            when (name) {
                "getQueue" -> { queueReads++; Resource.Success(QueueStatus(false, "", "", "", emptyList())) }
                "getHistory" -> Resource.Success(emptyList<HistoryItem>())
                else -> error(name)
            }
        }
        val (store, vm) = createViewModel(sab)
        try {
            runCurrent()
            vm.updateVisibility(isVisible = true, isAppInForeground = true)
            runCurrent()
            vm.selectSegment(DownloadsSegment.HISTORY)
            runCurrent()
            assertFalse(vm.uiState.value.isLive)
            val onHistory = queueReads
            advanceTimeBy(30_000); runCurrent()
            assertEquals(onHistory, queueReads)

            vm.selectSegment(DownloadsSegment.ACTIVE)
            runCurrent()
            assertTrue(vm.uiState.value.isLive)
            advanceTimeBy(10_001); runCurrent()
            assertTrue(queueReads > onHistory)

            vm.updateVisibility(isVisible = true, isAppInForeground = false)
            assertFalse(vm.uiState.value.isLive)
            val backgrounded = queueReads
            advanceTimeBy(30_000); runCurrent()
            assertEquals(backgrounded, queueReads)
        } finally { store.clear() }
    }

    @Test fun historyFailureKeepsLastSuccessfulDataAndExposesAnError() = runTest {
        val history = HistoryItem("1", "Example", "Completed", "1 GB", 0, 0, "movies", null)
        var fail = false
        val sab = fakeRepository<SabnzbdRepository> { name, _ ->
            when (name) {
                "getQueue" -> Resource.Success(QueueStatus(false, "", "", "", emptyList()))
                "getHistory" -> if (fail) Resource.Error<List<HistoryItem>>("Server offline") else Resource.Success(listOf(history))
                else -> error(name)
            }
        }
        val (store, vm) = createViewModel(sab)
        try {
            runCurrent()
            vm.selectSegment(DownloadsSegment.HISTORY)
            vm.refresh(); runCurrent()
            fail = true
            vm.refresh(); runCurrent()
            assertEquals(listOf(history), vm.uiState.value.history)
            assertEquals("Server offline", vm.uiState.value.historyError)
            assertFalse(vm.uiState.value.isLoadingHistory)
        } finally { store.clear() }
    }

    @Test fun speedLimitUsesRepositoryAndReportsSuccess() = runTest {
        var limit: Int? = null
        val sab = fakeRepository<SabnzbdRepository> { name, args ->
            when (name) {
                "getQueue" -> Resource.Success(QueueStatus(false, "", "", "", emptyList()))
                "getHistory" -> Resource.Success(emptyList<HistoryItem>())
                "setSpeedLimit" -> { limit = args[0] as Int; Resource.Success(true) }
                else -> error(name)
            }
        }
        val (store, vm) = createViewModel(sab)
        try {
            runCurrent()
            vm.setSpeedLimit(50); runCurrent()
            assertEquals(50, limit)
            assertEquals("Speed limit set to 50% of maximum", vm.uiState.value.actionMessage)
            assertFalse(vm.uiState.value.actionIsError)
            assertFalse(vm.uiState.value.isUpdatingQueue)
        } finally { store.clear() }
    }

    private fun createViewModel(sab: SabnzbdRepository): Pair<ViewModelStore, DownloadsViewModel> {
        val settings = fakeRepository<SettingsRepository> { _, _ ->
            MutableStateFlow(ApiSettings(sabnzbdUrl = "http://sab", sabnzbdApiKey = "key"))
        }
        val sonarr = fakeRepository<SonarrRepository> { name, _ -> error(name) }
        val radarr = fakeRepository<RadarrRepository> { name, _ -> error(name) }
        val bazarr = fakeRepository<BazarrRepository> { name, _ ->
            check(name == "getSubtitleDataChanged"); MutableSharedFlow<Unit>()
        }
        val vm = DownloadsViewModel(sab, settings, sonarr, radarr, bazarr)
        return ViewModelStore().also { it.put("downloads", vm) } to vm
    }
}
