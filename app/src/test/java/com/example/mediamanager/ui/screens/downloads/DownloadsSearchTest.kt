package com.example.mediamanager.ui.screens.downloads

import com.example.mediamanager.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class DownloadsSearchTest {
    private val state = DownloadsUiState(
        downloads = listOf(Download("1", "Example movie", DownloadStatus.PAUSED, 0f, "1 GB", "1 GB", "", "", "cinema")),
        wantedItems = listOf(WantedItem.Episode(2, 10, "Space Show", 2, 3, "Pilot", null, null)),
        history = listOf(HistoryItem("3", "Other movie", "Failed", "1 GB", 0, 0, "movies", "Disk full")),
        isPaused = true, error = "Offline", hasLoaded = true
    )

    @Test fun blankQueryPreservesCompleteState() { assertSame(state, state.filteredBy("  ")) }
    @Test fun searchIgnoresCaseAndSurroundingWhitespace() {
        assertEquals(listOf("1"), state.filteredBy(" EXAMPLE ").downloads.map { it.id })
    }
    @Test fun searchFindsCategoriesStatusEpisodeNumbersAndFailureReasons() {
        assertEquals(1, state.filteredBy("cinema").downloads.size)
        assertEquals(1, state.filteredBy("paused").downloads.size)
        assertEquals(1, state.filteredBy("s02e03").wantedItems.size)
        assertEquals(1, state.filteredBy("disk full").history.size)
    }
    @Test fun noMatchesDoesNotAlterServerStatus() {
        val filtered = state.filteredBy("absent")
        assertTrue(filtered.downloads.isEmpty())
        assertTrue(filtered.wantedItems.isEmpty())
        assertTrue(filtered.history.isEmpty())
        assertTrue(filtered.isPaused)
        assertEquals("Offline", filtered.error)
    }
}
