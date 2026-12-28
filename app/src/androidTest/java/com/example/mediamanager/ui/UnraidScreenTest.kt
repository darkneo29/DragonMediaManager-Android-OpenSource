package com.example.mediamanager.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mediamanager.domain.model.*
import com.example.mediamanager.ui.components.CompactDiskCard
import com.example.mediamanager.ui.components.DockerContainerCard
import com.example.mediamanager.ui.components.ServerHealthWidget
import com.example.mediamanager.ui.components.StorageOverviewCard
import com.example.mediamanager.ui.components.SystemStatusCard
import com.example.mediamanager.ui.components.UnraidParityCard
import com.example.mediamanager.ui.components.VMCard
import com.example.mediamanager.ui.screens.server.ServerHealthSummary
import com.example.mediamanager.ui.theme.MediaManagerTheme
import com.example.mediamanager.ui.util.ProvideAdaptiveWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UnraidScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            ProvideAdaptiveWindowInfo(compose.activity) {
                MediaManagerTheme { content() }
            }
        }
    }

    @Test fun visibleMetricsAndCheckResultsDoNotImplyArrayValidity() {
        val info = UnraidServerInfo("Test Tower", "7.3.0", 7200, UnraidCpuInfo("Ryzen", 8, 12.0),
            UnraidMemoryUsage(100, 40, 60))
        val array = UnraidStorage(UnraidArrayState.STARTED, UnraidCapacity(100, 50, 50))
        show {
            Column {
                SystemStatusCard(info, array.state, false)
                StorageOverviewCard(array, 10, diskInventory = emptyList())
                UnraidParityCard(UnraidParityCheck("COMPLETED", null, null, "125", 0, 100, false, false))
            }
        }
        listOf("TEST TOWER", "CPU", "RAM", "12% · 8 cores", "40%", "Completed", "Errors: 0").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithText("Parity Valid").assertDoesNotExist()
        compose.onNodeWithText("Parity Invalid").assertDoesNotExist()
    }

    @Test fun diskWarningsRequireCurrentFilesystemReadings() {
        val current = mutableStateOf(true)
        val capacity = UnraidCapacity(1_000_000_000_000, 982_000_000_000, 18_000_000_000)
        val disk = UnraidDiskInfo("cache", "Download cache", 2_000_000_000_000, capacity.used,
            UnraidDiskStatus.HEALTHY, 40, UnraidDiskType.CACHE, filesystemCapacity = capacity)
        show {
            Column {
                CompactDiskCard(disk, true, 10, readingsCurrent = current.value)
                CompactDiskCard(disk.copy(name = "Cache member", filesystemCapacity = null), false, 10)
            }
        }
        compose.onNodeWithText("104°F").assertIsDisplayed()
        compose.onNodeWithText("${capacity.formattedFree} free").assertIsDisplayed()
        compose.onNodeWithText("Critically low space").assertIsDisplayed()
        compose.onNodeWithText("Filesystem usage unavailable").assertIsDisplayed()
        compose.runOnIdle { current.value = false }
        compose.onNodeWithText("Last known usage").assertIsDisplayed()
        compose.onNodeWithText("Critically low space").assertDoesNotExist()
    }

    @Test fun viewerCanInspectButCannotRestartOrStop() {
        val viewer = UnraidCapabilities(identity = UnraidIdentity(listOf("VIEWER"), emptyList()))
        val plex = UnraidDockerContainer("server:plex", "/Plex", "plex:latest", UnraidContainerState.RUNNING, "Up", true)
        var inspections = 0
        show {
            DockerContainerCard(plex, viewer, {}, {}, {}, onInspect = { inspections++ })
        }
        compose.onNodeWithContentDescription("Restart Plex").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Stop Plex").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Details for Plex").performClick()
        compose.runOnIdle { assertEquals(1, inspections) }
    }

    @Test fun longPressOnlyOpensVmMenuAndNeverSendsGracefulStop() {
        val vm = UnraidVm("vm1", "Linux", "uuid", UnraidVmState.RUNNING)
        var gracefulStops = 0
        var confirmations = 0
        show {
            VMCard(vm, UnraidCapabilities(), onStart = {}, onStop = { gracefulStops++ }, onRestart = {},
                onRequestForceStop = { confirmations++ }, onPause = {}, onResume = {})
        }
        compose.onNodeWithContentDescription("Stop Linux").performTouchInput { longClick() }
        compose.onNodeWithText("Force Stop").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(0, gracefulStops)
            assertEquals(0, confirmations)
        }
        compose.onNodeWithText("Force Stop").performClick()
        compose.runOnIdle {
            assertEquals(0, gracefulStops)
            assertEquals(1, confirmations)
        }
    }

    @Test fun homeHidesUnreachableServerAndRecoversWhenItReturns() {
        val state = mutableStateOf(ServerHealthSummary(isConfigured = true, hiddenForConnection = true))
        show { ServerHealthWidget(state.value, onTap = {}, onRetry = {}, showHeader = true) }
        compose.onNodeWithText("Server Health").assertDoesNotExist()
        compose.runOnIdle {
            state.value = state.value.copy(isLoading = false, hiddenForConnection = false, hostname = "Test Tower")
        }
        compose.onNodeWithText("Server Health").assertIsDisplayed()
        compose.onNodeWithText("TEST TOWER").assertIsDisplayed()
    }
}
