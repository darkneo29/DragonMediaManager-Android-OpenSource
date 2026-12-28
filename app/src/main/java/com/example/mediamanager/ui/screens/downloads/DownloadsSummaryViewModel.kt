package com.example.mediamanager.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.domain.model.QueueStatus
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Home-screen downloads overview (iOS `DashboardDownloadsWidget`). */
sealed interface DownloadsSummaryState {
    /** SABnzbd is not configured: the widget renders nothing. */
    data object Hidden : DownloadsSummaryState

    /** First fetch in progress. */
    data object Loading : DownloadsSummaryState

    /** Queue empty and running: collapsed "Downloads · Idle ›" row. */
    data object Idle : DownloadsSummaryState

    /** Last fetch failed. */
    data class Unavailable(val message: String) : DownloadsSummaryState

    /** Queue has items or is paused: header with "View All" and up to [DownloadsSummaryMapper.MAX_ITEMS] rows. */
    data class Active(
        val isPaused: Boolean,
        val items: List<DownloadsSummaryItem>,
        val totalCount: Int
    ) : DownloadsSummaryState
}

data class DownloadsSummaryItem(
    val id: String,
    val name: String,
    val status: String,
    val percent: Int,
    /** 0–1 */
    val progress: Float,
    val timeLeft: String
)

object DownloadsSummaryMapper {
    const val MAX_ITEMS = 4
    const val UNAVAILABLE_MESSAGE = "Download status unavailable. Open Downloads to retry."

    fun map(isConfigured: Boolean, queue: QueueStatus?, error: String?): DownloadsSummaryState = when {
        !isConfigured -> DownloadsSummaryState.Hidden
        error != null -> DownloadsSummaryState.Unavailable(UNAVAILABLE_MESSAGE)
        queue == null -> DownloadsSummaryState.Loading
        queue.downloads.isEmpty() && !queue.isPaused -> DownloadsSummaryState.Idle
        else -> DownloadsSummaryState.Active(
            isPaused = queue.isPaused,
            items = queue.downloads.take(MAX_ITEMS).map { download ->
                val progress = if (download.progress.isNaN()) 0f else download.progress.coerceIn(0f, 1f)
                DownloadsSummaryItem(
                    id = download.id,
                    name = download.name,
                    status = statusLabel(download.status),
                    percent = DownloadsFormatting.percent(progress),
                    progress = progress,
                    timeLeft = download.timeLeft.ifBlank { download.eta }
                )
            },
            totalCount = queue.downloads.size
        )
    }

    fun statusLabel(status: DownloadStatus): String =
        status.name.lowercase().replaceFirstChar { it.uppercase() }
}

/**
 * Polls the SABnzbd queue every 5 seconds while [setActive] is true (widget visible and app in
 * the foreground). Server changes discard the previous snapshot.
 */
@HiltViewModel
class DownloadsSummaryViewModel @Inject constructor(
    private val sabnzbdRepository: SabnzbdRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val _state = MutableStateFlow<DownloadsSummaryState>(DownloadsSummaryState.Hidden)
    val state: StateFlow<DownloadsSummaryState> = _state.asStateFlow()

    private var isConfigured = false
    private var widgetActive = false
    private var queue: QueueStatus? = null
    private var error: String? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .distinctUntilChangedBy { it.sabnzbdUrl to it.sabnzbdApiKey }
                .collect { settings ->
                    pollJob?.cancel()
                    pollJob = null
                    isConfigured = settings.isSabnzbdConfigured
                    queue = null
                    error = null
                    publish()
                    updatePolling()
                }
        }
    }

    /** Call with true while the widget is visible and the app is in the foreground. */
    fun setActive(active: Boolean) {
        widgetActive = active
        updatePolling()
    }

    private fun updatePolling() {
        if (widgetActive && isConfigured) {
            if (pollJob?.isActive == true) return
            pollJob = viewModelScope.launch {
                while (isActive) {
                    when (val result = sabnzbdRepository.getQueue()) {
                        is Resource.Success -> { queue = result.data; error = null }
                        is Resource.Error -> error = result.message ?: "unavailable"
                        is Resource.Loading -> Unit
                    }
                    publish()
                    delay(DownloadsPollingPolicy.REFRESH_INTERVAL_MS)
                }
            }
        } else {
            pollJob?.cancel()
            pollJob = null
        }
    }

    private fun publish() {
        _state.value = DownloadsSummaryMapper.map(isConfigured, queue, error)
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
    }
}
