package com.example.mediamanager.ui.screens.server

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.UnraidContainerLogs
import com.example.mediamanager.domain.model.UnraidContainerStats
import com.example.mediamanager.domain.model.UnraidSection
import com.example.mediamanager.testutil.fakeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.net.ConnectException

@OptIn(ExperimentalCoroutinesApi::class)
class ContainerDiagnosticsViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    private val logReads = mutableListOf<String>()
    private val subscriptions = mutableListOf<String>()
    private val closed = mutableListOf<String>()
    private var initialStreamFailures = 0
    private var logsError: String? = null

    private fun viewModel() = ContainerDiagnosticsViewModel(fakeRepository<UnraidRepository> { method, args ->
        val id = args.first() as String
        when (method) {
            "fetchContainerLogs" -> {
                logReads.add(id)
                if (logsError == null) UnraidSection(value = UnraidContainerLogs(id, emptyList(), null))
                else UnraidSection(error = logsError)
            }
            "containerStats" -> flow {
                subscriptions.add(id)
                try {
                    if (subscriptions.size <= initialStreamFailures) throw ConnectException("Offline")
                    emit(UnraidContainerStats(id, 2.5, "50 MB", 1.2, "0 B", "0 B"))
                    awaitCancellation()
                } finally {
                    closed.add(id)
                }
            }
            else -> error(method)
        }
    })

    @Test fun refreshingLogsPreservesStreamAndChangingContainersClosesIt() = runTest {
        val vm = viewModel()
        val store = ViewModelStore().also { it.put("diagnostics", vm) }
        try {
            vm.start("one")
            runCurrent()
            logsError = "No logs permission"
            vm.refresh()
            runCurrent()
            assertEquals(listOf("one", "one"), logReads)
            assertEquals(listOf("one"), subscriptions)
            assertEquals("one", vm.uiState.value.stats?.id)
            assertEquals(logsError, vm.uiState.value.logs.error)
            assertFalse(vm.uiState.value.isRefreshingLogs)
            logsError = null
            vm.start("two")
            assertNull(vm.uiState.value.stats)
            runCurrent()
            assertEquals(listOf("one"), closed)
            assertEquals("two", vm.uiState.value.stats?.id)
            assertEquals("two", vm.uiState.value.logs.value?.containerId)
            vm.stop()
            vm.refresh()
            runCurrent()
            assertEquals(listOf("one", "two"), closed)
            assertEquals(listOf("one", "one", "two"), logReads)
            assertEquals(ContainerDiagnosticsUiState(), vm.uiState.value)
        } finally {
            store.clear()
        }
    }

    @Test fun disconnectedStreamRetriesWithBackoffAndManualRefreshReconnectsOnlyOnce() = runTest {
        initialStreamFailures = 2
        val vm = viewModel()
        val store = ViewModelStore().also { it.put("diagnostics", vm) }
        try {
            vm.start("plex")
            runCurrent()
            assertEquals("Offline", vm.uiState.value.statsError)
            assertEquals("plex", vm.uiState.value.logs.value?.containerId)
            advanceTimeBy(1_999)
            assertEquals(1, subscriptions.size)
            advanceTimeBy(1)
            runCurrent()
            assertEquals(2, subscriptions.size)
            vm.refresh()
            runCurrent()
            assertEquals("plex", vm.uiState.value.stats?.id)
            assertNull(vm.uiState.value.statsError)
            advanceTimeBy(10_000)
            assertEquals(3, subscriptions.size)
            assertEquals(2, logReads.size)
        } finally {
            store.clear()
        }
        runCurrent()
        assertEquals(subscriptions, closed)
    }
}
