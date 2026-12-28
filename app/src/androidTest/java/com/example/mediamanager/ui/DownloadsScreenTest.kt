package com.example.mediamanager.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.mediamanager.data.local.datastore.ApiSettings
import com.example.mediamanager.data.repository.*
import com.example.mediamanager.domain.model.*
import com.example.mediamanager.ui.screens.downloads.DownloadsScreen
import com.example.mediamanager.ui.screens.downloads.DownloadsViewModel
import com.example.mediamanager.ui.theme.MediaManagerTheme
import com.example.mediamanager.ui.util.ProvideAdaptiveWindowInfo
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.*
import org.junit.runner.RunWith
import java.lang.reflect.Proxy
import java.io.File

@RunWith(AndroidJUnit4::class)
class DownloadsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val store = ViewModelStore()
    private lateinit var vm: DownloadsViewModel

    @After fun tearDown() { compose.runOnIdle { store.clear() } }

    @Test fun searchFiltersHistoryAndClearRestoresRows() {
        showScreen()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Search downloads").performTextInput("disk full")
        compose.onNodeWithText("Failed sample").assertExists()
        compose.onNodeWithText("Completed sample").assertDoesNotExist()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Completed sample").assertExists()
        screenshot("downloads-history.png")
    }

    @Test fun queueFailureDoesNotHideHealthySonarrQueue() {
        showScreen(failQueue = true)
        compose.onNodeWithText("SABnzbd offline", substring = true).assertExists()
        compose.onNodeWithText("Try Again").assertExists()
        compose.onNodeWithText("Activity").performClick()
        compose.onNodeWithText("Healthy series download").assertExists()
        screenshot("downloads-partial-failure.png")
        compose.onNodeWithText("Wanted").performClick()
        compose.onNodeWithText("History").performClick()
        compose.onNodeWithText("Completed sample").assertExists()
    }

    @Test fun arrOnlyOpensActivityAndSearchesWarningDetails() {
        showScreen(sabConfigured = false)
        compose.onNodeWithText("Healthy series download").assertExists()
        compose.onNodeWithText("Search downloads").performTextInput("destination")
        compose.onNodeWithText("Healthy series download").assertExists()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Search downloads").performTextInput("nonexistent")
        compose.onNodeWithText("No matches", substring = true).assertExists()
        compose.onNodeWithText("No Active Grabs").assertDoesNotExist()
        compose.onNodeWithText("Wanted").performClick()
        compose.onNodeWithText("All Caught Up!").assertDoesNotExist()
        compose.onNodeWithText("No matches", substring = true).assertExists()
    }

    private fun showScreen(failQueue: Boolean = false, sabConfigured: Boolean = true) {
        val settings = fake<SettingsRepository> { _, _ -> MutableStateFlow(ApiSettings(
            sabnzbdUrl = if (sabConfigured) "http://test.invalid" else "", sabnzbdApiKey = "test",
            sonarrUrl = "http://test.invalid", sonarrApiKey = "test")) }
        val sab = fake<SabnzbdRepository> { name, _ -> when (name) {
            "getQueue" -> if (failQueue) Resource.Error<QueueStatus>("SABnzbd offline")
                else Resource.Success(QueueStatus(false, "", "", "", emptyList()))
            "getHistory" -> Resource.Success(listOf(
                HistoryItem("1", "Completed sample", "Completed", "1 GB", 0, 0, "movies", null),
                HistoryItem("2", "Failed sample", "Failed", "2 GB", 0, 0, "movies", "Disk full")))
            else -> error(name)
        } }
        val sonarr = fake<SonarrRepository> { name, _ -> when (name) {
            "getQueueItems" -> Resource.Success(listOf(ArrQueueItem(1, "Sonarr", "Healthy series download",
                "downloading", "warning", 100L, 50L, "1 min", statusMessages = listOf("Destination unavailable"))))
            "getActivityHistory", "getBlocklist" -> Resource.Success(emptyList<ArrActivityRecord>())
            "getWantedMissing", "getWantedCutoff" -> Resource.Success(emptyList<WantedItem>())
            else -> error(name)
        } }
        val radarr = fake<RadarrRepository> { name, _ -> error(name) }
        val bazarr = fake<BazarrRepository> { name, _ ->
            check(name == "getSubtitleDataChanged"); MutableSharedFlow<Unit>()
        }
        compose.runOnUiThread {
            vm = DownloadsViewModel(sab, settings, sonarr, radarr, bazarr)
            store.put("downloads", vm)
        }
        compose.setContent {
            ProvideAdaptiveWindowInfo(compose.activity) {
                MediaManagerTheme { DownloadsScreen(viewModel = vm) }
            }
        }
        compose.waitUntil(10_000) { vm.uiState.value.hasLoaded }
    }

    private fun screenshot(name: String) {
        val directory = InstrumentationRegistry.getInstrumentation().targetContext.externalCacheDir!!
        File(directory, name).outputStream().use {
            compose.onRoot().captureToImage().asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private inline fun <reified T> fake(crossinline call: (String, Array<out Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, args ->
            call(method.name, args ?: emptyArray())
        } as T
}
