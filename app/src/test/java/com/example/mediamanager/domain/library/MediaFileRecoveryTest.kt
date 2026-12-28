package com.example.mediamanager.domain.library

import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.MediaDownloadHistory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFileRecoveryTest {

    private val movie = MediaFileTarget(MediaFileTarget.Kind.MOVIE, libraryId = 9991, id = 81, title = "Example", fileName = "bad.mkv")

    private val history = listOf(
        MediaDownloadHistory(id = 1, movieId = 9991, eventType = "grabbed", sourceTitle = "Older copy", downloadId = "old"),
        MediaDownloadHistory(id = 2, movieId = 9991, eventType = "grabbed", sourceTitle = "Bad copy", downloadId = "bad"),
        MediaDownloadHistory(
            id = 3, movieId = 9991, eventType = "downloadFolderImported", sourceTitle = "Bad copy", downloadId = "bad",
            data = mapOf("fileId" to "81", "downloadClientName" to null)
        )
    )

    /** Scripted fake: each step either succeeds or throws, and every call is recorded. */
    private class FakeService(
        override val target: MediaFileTarget,
        var historyResult: () -> List<MediaDownloadHistory> = { emptyList() },
        var episodesResult: () -> List<Episode> = { emptyList() },
        val deleteFailures: MutableList<String?> = mutableListOf(),
        val blockFailures: MutableList<String?> = mutableListOf(),
        val searchFailures: MutableList<String?> = mutableListOf(),
        var ownerMatches: Boolean = true
    ) : MediaFileRecoveryService {
        val calls = mutableListOf<String>()
        var searchedEpisodes: List<Int>? = null

        override suspend fun history(): List<MediaDownloadHistory> { calls += "history"; return historyResult() }
        override suspend fun affectedEpisodes(): List<Episode> { calls += "episodes"; return episodesResult() }
        override suspend fun deleteFile() {
            calls += "verify"
            if (!ownerMatches) throw RecoveryException("This file no longer belongs to this title.")
            calls += "delete"
            deleteFailures.removeFirstOrNull()?.let { throw RecoveryException(it) }
        }
        override suspend fun blockRelease(historyId: Int) {
            calls += "block:$historyId"
            blockFailures.removeFirstOrNull()?.let { throw RecoveryException(it) }
        }
        override suspend fun search(episodeIds: List<Int>) {
            calls += "search"
            searchFailures.removeFirstOrNull()?.let { throw RecoveryException(it) }
            searchedEpisodes = episodeIds
        }
    }

    @Test fun matchesExactFileHistoryRatherThanLatestOrSimilarTitle() {
        assertEquals(2, MediaDownloadHistoryMatcher.matchingGrab(movie, history)?.id)
        assertNull(MediaDownloadHistoryMatcher.matchingGrab(movie.copy(id = 82), history))
        assertNull(MediaDownloadHistoryMatcher.matchingGrab(movie.copy(libraryId = 9992), history))
        val conflicting = history + MediaDownloadHistory(
            id = 4, movieId = 9991, eventType = "downloadFolderImported", sourceTitle = "Other", downloadId = "old",
            data = mapOf("FileId" to "81")
        )
        assertNull(MediaDownloadHistoryMatcher.matchingGrab(movie, conflicting))
    }

    @Test fun replacementDeletesThenBlocklistsThenSearches() = runTest {
        val service = FakeService(movie, historyResult = { history })
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        var deletedCallbacks = 0
        recovery.recover(blockRelease = true, search = true) { deletedCallbacks++ }
        val state = recovery.state.value
        assertTrue(state.completed && state.fileDeleted && state.releaseBlocked && state.searchQueued)
        assertEquals(1, deletedCallbacks)
        assertEquals(listOf("episodes", "history", "verify", "delete", "block:2", "search"), service.calls)
        assertTrue(state.steps.all { it.status == RecoveryStepStatus.DONE })
    }

    @Test fun failedBlocklistStopsSearchAndRetryDoesNotDeleteAgain() = runTest {
        val service = FakeService(movie, historyResult = { history }, blockFailures = mutableListOf("HTTP 500"))
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        recovery.recover(blockRelease = true, search = true)
        var state = recovery.state.value
        assertTrue(state.fileDeleted && !state.releaseBlocked && !state.searchQueued)
        assertTrue(state.errorMessage!!.startsWith("The file was deleted."))
        assertEquals(RecoveryStepStatus.FAILED, state.steps[1].status)
        // Different arguments cannot downgrade the confirmed plan.
        recovery.recover(blockRelease = false, search = false)
        state = recovery.state.value
        assertTrue(state.completed)
        assertEquals(1, service.calls.count { it == "delete" })
        assertEquals(1, service.calls.count { it == "search" })
        assertEquals(2, service.calls.count { it.startsWith("block") })
    }

    @Test fun searchFailureRetryKeepsCompletedSteps() = runTest {
        val service = FakeService(movie, historyResult = { history }, searchFailures = mutableListOf("HTTP 503"))
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        recovery.recover(blockRelease = true, search = true)
        assertTrue(recovery.state.value.run { fileDeleted && releaseBlocked && !searchQueued })
        assertTrue(recovery.state.value.errorMessage!!.contains("The release was marked failed."))
        recovery.recover(blockRelease = true, search = true)
        assertTrue(recovery.state.value.completed)
        assertEquals(1, service.calls.count { it.startsWith("block") })
        assertEquals(1, service.calls.count { it == "delete" })
    }

    @Test fun deleteFailureNeverBlocklistsOrSearches() = runTest {
        val service = FakeService(movie, historyResult = { history }, deleteFailures = mutableListOf("HTTP 403"))
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        recovery.recover(blockRelease = true, search = true)
        val state = recovery.state.value
        assertFalse(state.fileDeleted || state.completed)
        assertTrue(state.errorMessage!!.startsWith("File deletion was not confirmed."))
        assertFalse(service.calls.any { it.startsWith("block") || it == "search" })
    }

    @Test fun wrongFileOwnershipStopsDeletion() = runTest {
        val service = FakeService(movie, historyResult = { history }, ownerMatches = false)
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        recovery.recover(blockRelease = false, search = false)
        assertFalse(recovery.state.value.fileDeleted)
        assertFalse("delete" in service.calls)
    }

    @Test fun deleteOnlyWorksWithoutHistoryAndDoesNotSearch() = runTest {
        val service = FakeService(movie, historyResult = { throw RecoveryException("HTTP 503") })
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        assertNull(recovery.state.value.matchedRelease)
        assertTrue(recovery.state.value.preparationMessage!!.startsWith("Download history is unavailable"))
        recovery.recover(blockRelease = true, search = false) // block ignored: no matched release
        assertFalse(recovery.state.value.hasStarted)
        recovery.recover(blockRelease = false, search = false)
        val state = recovery.state.value
        assertTrue(state.completed && state.fileDeleted && !state.searchQueued)
        assertFalse("search" in service.calls)
        assertEquals(listOf(RecoveryStepKind.DELETE_FILE), state.steps.map { it.kind })
    }

    @Test fun multiEpisodeReplacementSearchesEveryLinkedEpisode() = runTest {
        val target = MediaFileTarget(MediaFileTarget.Kind.EPISODE, libraryId = 9991, id = 81, title = "Example", fileName = "double.mkv")
        val episodes = listOf(episode(11, 1), episode(12, 2))
        val service = FakeService(target, episodesResult = { episodes })
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        assertEquals(listOf(11, 12), recovery.state.value.episodes.map { it.id })
        assertTrue(recovery.state.value.preparationMessage!!.contains("could not be verified"))
        recovery.recover(blockRelease = false, search = true)
        assertTrue(recovery.state.value.completed)
        assertEquals(listOf(11, 12), service.searchedEpisodes)
    }

    @Test fun episodeFileWithoutLinkedEpisodesCannotSearch() = runTest {
        val target = MediaFileTarget(MediaFileTarget.Kind.EPISODE, libraryId = 1, id = 2, title = "Show", fileName = "a.mkv")
        val service = FakeService(target, episodesResult = { throw RecoveryException("offline") })
        val recovery = MediaFileRecovery(service)
        recovery.prepare()
        assertFalse(recovery.state.value.canSearch)
        assertTrue(recovery.state.value.preparationMessage!!.startsWith("Could not load the episodes"))
        recovery.recover(blockRelease = false, search = true)
        assertFalse(recovery.state.value.hasStarted)
    }

    @Test fun confirmationMessageExplainsBlocklistAndEpisodes() {
        val matched = MediaFileRecoveryState(isMovie = false, episodes = listOf(episode(11, 1)), matchedRelease = history[1])
        val target = movie.copy(kind = MediaFileTarget.Kind.EPISODE)
        val replace = MediaFileRecovery.confirmationMessage(target, matched, replace = true, blockBadRelease = true)
        assertTrue(replace.contains("This file contains: S01E01."))
        assertTrue(replace.contains("marked failed and blocklisted"))
        val noBlock = MediaFileRecovery.confirmationMessage(target, matched, replace = true, blockBadRelease = false)
        assertTrue(noBlock.contains("No release will be blocklisted"))
        val deleteOnly = MediaFileRecovery.confirmationMessage(target, matched, replace = false, blockBadRelease = true)
        assertTrue(deleteOnly.contains("deletion settings apply"))
    }

    private fun episode(id: Int, number: Int) = Episode(
        id = id, seriesId = 9991, seasonNumber = 1, episodeNumber = number, title = "E$number",
        airDate = "2020-01-0$number", overview = "", hasFile = true, monitored = true, grabbed = false, episodeFileId = 81
    )
}
