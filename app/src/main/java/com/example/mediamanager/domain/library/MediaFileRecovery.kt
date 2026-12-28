package com.example.mediamanager.domain.library

import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.MediaDownloadHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The movie or episode file selected for management (iOS `MediaFileTarget`). */
data class MediaFileTarget(
    val kind: Kind,
    /** Radarr movie ID or Sonarr series ID. */
    val libraryId: Int,
    /** Movie file or episode file ID. */
    val id: Int,
    val title: String,
    val fileName: String
) {
    enum class Kind { MOVIE, EPISODE }

    val serviceName: String get() = if (kind == Kind.MOVIE) "Radarr" else "Sonarr"
}

/** Error with a user-facing message raised by a [MediaFileRecoveryService]. */
class RecoveryException(message: String) : Exception(message)

/**
 * Server operations used by [MediaFileRecovery]. Each call throws on failure so a partially
 * completed recovery can resume from the first unfinished step.
 */
interface MediaFileRecoveryService {
    val target: MediaFileTarget

    /** Download history for the target's movie/series. */
    suspend fun history(): List<MediaDownloadHistory>

    /** Episodes linked to the target episode file (empty for movies). */
    suspend fun affectedEpisodes(): List<Episode>

    /** Re-checks file ownership, then deletes the file. */
    suspend fun deleteFile()

    /** Marks the given history record failed (blocklists the release). */
    suspend fun blockRelease(historyId: Int)

    /** Requests a replacement search (movie search, or episode search for [episodeIds]). */
    suspend fun search(episodeIds: List<Int>)
}

object MediaDownloadHistoryMatcher {
    /**
     * Finds the grab that produced the target file. File identity is authoritative: only an
     * imported record whose `fileId` equals the target links to a download ID, and that ID must be
     * unique. Similar titles, filenames and paths are never used as fallbacks.
     */
    fun matchingGrab(target: MediaFileTarget, history: List<MediaDownloadHistory>): MediaDownloadHistory? {
        val relevant = history.filter {
            if (target.kind == MediaFileTarget.Kind.MOVIE) it.movieId == target.libraryId else it.seriesId == target.libraryId
        }
        val imports = relevant.filter { record ->
            record.eventType == "downloadFolderImported" &&
                record.data.entries.firstOrNull { it.key.equals("fileid", ignoreCase = true) }
                    ?.value?.trim()?.toIntOrNull() == target.id
        }
        val downloadIds = imports.mapNotNull { it.downloadId?.takeIf(String::isNotEmpty) }.toSet()
        val downloadId = downloadIds.singleOrNull() ?: return null
        return relevant
            .filter { it.eventType == "grabbed" && it.downloadId == downloadId }
            .maxByOrNull { it.id }
    }
}

enum class RecoveryStepKind(val label: String) {
    DELETE_FILE("Delete file"),
    BLOCKLIST_RELEASE("Mark original release failed"),
    SEARCH("Request replacement search")
}

enum class RecoveryStepStatus { PENDING, RUNNING, DONE, FAILED }

data class RecoveryStep(val kind: RecoveryStepKind, val status: RecoveryStepStatus)

data class MediaFileRecoveryState(
    val isMovie: Boolean = true,
    val episodes: List<Episode> = emptyList(),
    val matchedRelease: MediaDownloadHistory? = null,
    val preparationMessage: String? = null,
    val isPreparing: Boolean = true,
    val isWorking: Boolean = false,
    val errorMessage: String? = null,
    val fileDeleted: Boolean = false,
    val releaseBlocked: Boolean = false,
    val searchQueued: Boolean = false,
    val completed: Boolean = false,
    val requestedBlock: Boolean? = null,
    val requestedSearch: Boolean? = null,
    val runningStep: RecoveryStepKind? = null
) {
    /** Movies can always search; episode files need at least one linked episode. */
    val canSearch: Boolean get() = isMovie || episodes.isNotEmpty()

    /** True once a recovery plan has been confirmed; the plan can no longer change. */
    val hasStarted: Boolean get() = requestedSearch != null

    /** Ordered steps of the confirmed plan with their progress. */
    val steps: List<RecoveryStep>
        get() {
            if (!hasStarted) return emptyList()
            val kinds = buildList {
                add(RecoveryStepKind.DELETE_FILE)
                if (requestedBlock == true) add(RecoveryStepKind.BLOCKLIST_RELEASE)
                if (requestedSearch == true) add(RecoveryStepKind.SEARCH)
            }
            val firstUnfinished = kinds.firstOrNull { !isDone(it) }
            return kinds.map { kind ->
                val status = when {
                    isDone(kind) -> RecoveryStepStatus.DONE
                    isWorking && runningStep == kind -> RecoveryStepStatus.RUNNING
                    errorMessage != null && kind == firstUnfinished -> RecoveryStepStatus.FAILED
                    else -> RecoveryStepStatus.PENDING
                }
                RecoveryStep(kind, status)
            }
        }

    private fun isDone(kind: RecoveryStepKind): Boolean = when (kind) {
        RecoveryStepKind.DELETE_FILE -> fileDeleted
        RecoveryStepKind.BLOCKLIST_RELEASE -> releaseBlocked
        RecoveryStepKind.SEARCH -> searchQueued
    }
}

/**
 * Port of the iOS `MediaFileRecoveryModel`: deletes a file, optionally blocklists the exact
 * release that produced it, then requests a replacement search. Progress is recorded after each
 * successful step, so retrying never repeats a completed step (in particular, never deletes twice).
 */
class MediaFileRecovery(private val service: MediaFileRecoveryService) {

    private val _state = MutableStateFlow(
        MediaFileRecoveryState(isMovie = service.target.kind == MediaFileTarget.Kind.MOVIE)
    )
    val state: StateFlow<MediaFileRecoveryState> = _state.asStateFlow()

    val target: MediaFileTarget get() = service.target

    /** Loads linked episodes and verifies download history. No-op once recovery started. */
    suspend fun prepare() {
        if (_state.value.hasStarted) return
        _state.update { it.copy(isPreparing = true, preparationMessage = null) }
        var message: String? = null
        var episodes = _state.value.episodes
        try {
            episodes = service.affectedEpisodes()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            message = "Could not load the episodes in this file. Automatic replacement is unavailable; you can still delete the file."
        }
        var matched: MediaDownloadHistory? = null
        try {
            matched = MediaDownloadHistoryMatcher.matchingGrab(service.target, service.history())
            if (matched == null && message == null) {
                message = "The original release could not be verified in download history. A search may download the same release again."
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            matched = null
            message = "Download history is unavailable. Blocklisting is unavailable; a search may download the same release again."
        }
        _state.update {
            it.copy(episodes = episodes, matchedRelease = matched, preparationMessage = message, isPreparing = false)
        }
    }

    /**
     * Runs (or resumes) recovery. The first call fixes the plan; later calls (retries) ignore
     * their arguments and continue from the first unfinished step.
     */
    suspend fun recover(blockRelease: Boolean, search: Boolean, onFileDeleted: () -> Unit = {}) {
        val current = _state.value
        if (current.isWorking || current.isPreparing || current.completed) return
        val shouldBlock = current.requestedBlock ?: blockRelease
        val shouldSearch = current.requestedSearch ?: search
        if (shouldSearch && !current.canSearch) return
        if (shouldBlock && current.matchedRelease == null) return
        _state.update {
            it.copy(requestedBlock = shouldBlock, requestedSearch = shouldSearch, isWorking = true, errorMessage = null)
        }
        try {
            if (!_state.value.fileDeleted) {
                _state.update { it.copy(runningStep = RecoveryStepKind.DELETE_FILE) }
                service.deleteFile()
                _state.update { it.copy(fileDeleted = true) }
                onFileDeleted()
            }
            val release = _state.value.matchedRelease
            if (shouldBlock && !_state.value.releaseBlocked && release != null) {
                _state.update { it.copy(runningStep = RecoveryStepKind.BLOCKLIST_RELEASE) }
                service.blockRelease(release.id)
                _state.update { it.copy(releaseBlocked = true) }
            }
            if (shouldSearch && !_state.value.searchQueued) {
                _state.update { it.copy(runningStep = RecoveryStepKind.SEARCH) }
                service.search(_state.value.episodes.map { it.id })
                _state.update { it.copy(searchQueued = true) }
            }
            _state.update { it.copy(completed = true, isWorking = false, runningStep = null) }
        } catch (e: Exception) {
            if (e is CancellationException) {
                _state.update { it.copy(isWorking = false, runningStep = null) }
                throw e
            }
            val snapshot = _state.value
            val progress = if (snapshot.fileDeleted) "The file was deleted. " else "File deletion was not confirmed. "
            val block = if (snapshot.releaseBlocked) "The release was marked failed. " else ""
            val reason = e.message?.trim()?.trimEnd('.')?.plus(".") ?: "The request failed."
            _state.update {
                it.copy(
                    isWorking = false,
                    runningStep = null,
                    errorMessage = "$progress$block$reason Retry continues from the unfinished step."
                )
            }
        }
    }

    companion object {
        /** Confirmation text shown before running an action (iOS `confirmationMessage`). */
        fun confirmationMessage(
            target: MediaFileTarget,
            state: MediaFileRecoveryState,
            replace: Boolean,
            blockBadRelease: Boolean
        ): String = buildString {
            append("Delete ${target.fileName} from disk? The title stays in your library.")
            if (state.episodes.isNotEmpty()) {
                append(" This file contains: ")
                append(state.episodes.joinToString(", ") { "S%02dE%02d".format(it.seasonNumber, it.episodeNumber) })
                append(".")
            }
            if (replace) {
                if (blockBadRelease && state.matchedRelease != null) {
                    append(" The matched release will be marked failed and blocklisted before searching. For a season pack, the server may also search other episodes from that release.")
                } else {
                    append(" No release will be blocklisted, so the same copy could be downloaded again.")
                }
            } else {
                append(" Your server's deletion settings apply; monitored content may download again automatically.")
            }
        }
    }
}
