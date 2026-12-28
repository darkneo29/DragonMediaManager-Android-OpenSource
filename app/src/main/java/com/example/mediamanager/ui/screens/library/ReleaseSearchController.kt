package com.example.mediamanager.ui.screens.library

import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** State of an open manual (interactive) release search (iOS `ReleaseSearchSheet`). */
data class ReleaseSearchState(
    val title: String,
    val isLoading: Boolean = true,
    val error: String? = null,
    val releases: List<MovieRelease> = emptyList(),
    val grabbingGuid: String? = null,
    val grabError: String? = null
)

/** Ordering and eligibility rules for manual search results. */
object ReleaseRules {
    /** Approved releases first, then rejected, preserving the server's quality ranking in each group. */
    fun order(releases: List<MovieRelease>): List<MovieRelease> =
        releases.filter { !it.rejected } + releases.filter { it.rejected }

    /** A release can be sent to the download client only with a guid and indexer. */
    fun canGrab(release: MovieRelease): Boolean = release.guid.isNotBlank() && release.indexerId > 0

    fun rejectionSummary(release: MovieRelease): String =
        release.rejections.filter { it.isNotBlank() }.joinToString("; ")

    /** Confirmation message; rejected releases spell out the server's reasons. */
    fun confirmationMessage(release: MovieRelease): String = if (release.rejected) {
        val reasons = rejectionSummary(release).ifBlank { "The release was not approved." }
        "${release.title}\n\nServer rejection reasons: $reasons\n\nContinue only if you intend to override these preferences. The server may still refuse the download or import."
    } else {
        "${release.title}\n\nThis sends the release to your download client."
    }

    fun confirmButtonLabel(release: MovieRelease): String =
        if (release.rejected) "Download Despite Rejections" else "Download Release"
}

/**
 * Drives a manual search sheet: loading, retrying and grabbing a release. Failures keep the
 * results so the user can retry another release.
 */
class ReleaseSearchController(private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<ReleaseSearchState?>(null)
    val state: StateFlow<ReleaseSearchState?> = _state.asStateFlow()

    private var loader: (suspend () -> Resource<List<MovieRelease>>)? = null
    private var grabber: (suspend (MovieRelease) -> Resource<Unit>)? = null
    private var onGrabbed: (() -> Unit)? = null
    private var job: Job? = null

    fun open(
        title: String,
        load: suspend () -> Resource<List<MovieRelease>>,
        grab: suspend (MovieRelease) -> Resource<Unit>,
        onGrabbed: () -> Unit = {}
    ) {
        job?.cancel()
        loader = load
        grabber = grab
        this.onGrabbed = onGrabbed
        _state.value = ReleaseSearchState(title = title)
        reload()
    }

    fun reload() {
        val load = loader ?: return
        val current = _state.value ?: return
        if (current.grabbingGuid != null) return
        job?.cancel()
        _state.value = current.copy(isLoading = true, error = null, grabError = null)
        job = scope.launch {
            when (val result = load()) {
                is Resource.Success -> _state.update {
                    it?.copy(isLoading = false, releases = ReleaseRules.order(result.data.orEmpty()))
                }
                is Resource.Error -> _state.update {
                    it?.copy(isLoading = false, error = result.message ?: "Could not search indexers.")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Sends a confirmed release to the download client; dismisses on success. */
    fun grab(release: MovieRelease) {
        val grab = grabber ?: return
        val current = _state.value ?: return
        if (current.grabbingGuid != null || !ReleaseRules.canGrab(release)) return
        job?.cancel()
        _state.value = current.copy(grabbingGuid = release.guid, grabError = null)
        job = scope.launch {
            when (val result = grab(release)) {
                is Resource.Success -> {
                    _state.value = null
                    onGrabbed?.invoke()
                }
                is Resource.Error -> _state.update {
                    it?.copy(grabbingGuid = null, grabError = "Could not download this release: ${result.message ?: "Request failed"}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun dismiss() {
        if (_state.value?.grabbingGuid != null) return
        job?.cancel()
        _state.value = null
    }
}
