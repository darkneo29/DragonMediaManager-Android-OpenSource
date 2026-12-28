package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddOptionsFailureTest {
    private val cannotReach = "Cannot reach Radarr. Check your connection and that the server is running, then retry."

    @Test fun networkErrorsMapToCannotReach() {
        listOf(
            "Failed to fetch quality profiles: Unable to resolve host \"radarr.local\": No address associated with hostname",
            "Failed to fetch root folders: failed to connect to /10.123.45.5 (port 7878) after 30000ms",
            "Search failed: timeout",
            "Failed to fetch quality profiles: Connection refused"
        ).forEach { assertEquals(it, cannotReach, AddOptionsFailure.message(it, "Radarr")) }
    }

    @Test fun otherErrorsKeepDetail() {
        assertEquals(
            "Could not load Sonarr profiles or root folders: HTTP 401 Unauthorized",
            AddOptionsFailure.message("HTTP 401 Unauthorized", "Sonarr")
        )
        assertNull(AddOptionsFailure.connectionMessage("HTTP 500", "Sonarr"))
    }

    @Test fun missingOptionsMessage() {
        assertEquals(
            "Set up a quality profile and root folder in Radarr, then retry.",
            AddOptionsFailure.missingOptions("Radarr", profilesEmpty = true, foldersEmpty = false)
        )
        assertNull(AddOptionsFailure.missingOptions("Radarr", profilesEmpty = false, foldersEmpty = false))
    }

    @Test fun addFailureMapping() {
        assertEquals("Movie already in library", AddOptionsFailure.addFailureMessage("This movie has already been added", "Radarr", "movie"))
        assertEquals(cannotReach, AddOptionsFailure.addFailureMessage("Failed to add movie: timeout", "Radarr", "movie"))
        assertEquals("Bad request", AddOptionsFailure.addFailureMessage("Bad request", "Radarr", "movie"))
    }

    @Test fun cachedEmptyOptionsAreRefetchedWithForceRefresh() = runTest {
        val profileCalls = mutableListOf<Boolean>()
        val folderCalls = mutableListOf<Boolean>()
        val result = loadAddOptions(
            server = "Radarr",
            forceRefresh = false,
            profiles = { force ->
                profileCalls += force
                Resource.Success(if (force) listOf(QualityProfile(1, "HD")) else emptyList())
            },
            folders = { force ->
                folderCalls += force
                Resource.Success(listOf(RootFolder(1, "/movies", 0)))
            },
            tags = { Resource.Success(emptyList<MediaTag>()) }
        )
        assertEquals(listOf(false, true), profileCalls)
        assertEquals(listOf(false), folderCalls)
        assertNull(result.errorMessage)
        assertEquals(1, result.qualityProfiles.size)
    }

    @Test fun retryBypassesCacheAndReportsMissingOptions() = runTest {
        val calls = mutableListOf<Boolean>()
        val result = loadAddOptions(
            server = "Sonarr",
            forceRefresh = true,
            profiles = { force -> calls += force; Resource.Success(emptyList<QualityProfile>()) },
            folders = { force -> calls += force; Resource.Success(emptyList<RootFolder>()) },
            tags = { Resource.Success(emptyList<MediaTag>()) }
        )
        assertEquals(listOf(true, true), calls)
        assertEquals("Set up a quality profile and root folder in Sonarr, then retry.", result.errorMessage)
    }

    @Test fun connectionFailureAndTagFailure() = runTest {
        val failed = loadAddOptions(
            server = "Radarr",
            forceRefresh = false,
            profiles = { Resource.Error("Failed to fetch quality profiles: Unable to resolve host") },
            folders = { Resource.Success(listOf(RootFolder(1, "/movies", 0))) },
            tags = { Resource.Success(emptyList<MediaTag>()) }
        )
        assertEquals(cannotReach, failed.errorMessage)
        assertFalse(AddOptionsState(MovieAddOptions(), isLoading = false, errorMessage = failed.errorMessage).canAdd)

        val tagsDown = loadAddOptions(
            server = "Radarr",
            forceRefresh = false,
            profiles = { Resource.Success(listOf(QualityProfile(1, "HD"))) },
            folders = { Resource.Success(listOf(RootFolder(1, "/movies", 0))) },
            tags = { Resource.Error("boom") }
        )
        assertTrue(tagsDown.tagsUnavailable)
        assertNull(tagsDown.errorMessage)
    }
}
