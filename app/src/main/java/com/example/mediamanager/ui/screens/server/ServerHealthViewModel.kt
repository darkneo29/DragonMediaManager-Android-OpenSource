package com.example.mediamanager.ui.screens.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.local.datastore.UnraidDisplayPreferences
import com.example.mediamanager.data.local.datastore.UnraidPreferencesStore
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.StorageWarningLevel
import com.example.mediamanager.domain.model.UnraidArrayState
import com.example.mediamanager.domain.model.UnraidCapacity
import com.example.mediamanager.domain.model.UnraidOverview
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Compact server health for the Home screen widget (iOS `ServerHealthWidget` state).
 * Unavailable sections are never reported as zero or healthy.
 */
data class ServerHealthSummary(
    val isConfigured: Boolean = false,
    val isLoading: Boolean = true,
    /** Nothing usable was received ("Server unavailable / Tap to retry"). */
    val hasError: Boolean = false,
    /** The widget hides itself until the first load and while the server is unreachable. */
    val hiddenForConnection: Boolean = true,
    val hostname: String? = null,
    val arrayState: UnraidArrayState? = null,
    val capacity: UnraidCapacity? = null,
    /** Whether storage readings are current (warnings only use current readings). */
    val storageCurrent: Boolean = false,
    val runningContainers: Int = 0,
    val totalContainers: Int = 0,
    val containersKnown: Boolean = false,
    val sectionErrors: List<String> = emptyList(),
    val warningThresholdPercent: Int = UnraidDisplayPreferences.DEFAULT_WARNING_PERCENT
) {
    val isVisible: Boolean get() = isConfigured && !hiddenForConnection

    val warningLevel: StorageWarningLevel?
        get() = capacity?.warningLevel(warningThresholdPercent, storageCurrent && arrayState?.isOnline == true)

    companion object {
        fun from(overview: UnraidOverview, thresholdPercent: Int): ServerHealthSummary {
            val containers = overview.containers.value
            return ServerHealthSummary(
                isConfigured = true,
                isLoading = false,
                hasError = overview.system.value == null && overview.storage.value == null && containers == null,
                hiddenForConnection = overview.connectionUnavailable,
                hostname = overview.system.value?.hostname,
                arrayState = overview.storage.value?.state,
                capacity = overview.storage.value?.capacity,
                storageCurrent = overview.storage.error == null,
                runningContainers = containers?.count { it.state.isRunning } ?: 0,
                totalContainers = containers?.size ?: 0,
                containersKnown = containers != null && overview.containers.error == null,
                sectionErrors = overview.errors,
                warningThresholdPercent = thresholdPercent
            )
        }

        fun failure(message: String, thresholdPercent: Int): ServerHealthSummary = ServerHealthSummary(
            isConfigured = true,
            isLoading = false,
            hasError = true,
            hiddenForConnection = false,
            sectionErrors = listOf(message),
            warningThresholdPercent = thresholdPercent
        )
    }
}

/**
 * Drives [com.example.mediamanager.ui.components.ServerHealthWidget]. Refreshes every 30 seconds
 * while [onVisible] is active; uses the repository's section caches, so it is cheap to share with
 * the Server screen.
 */
@HiltViewModel
class ServerHealthViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val repository: UnraidRepository,
    private val preferencesStore: UnraidPreferencesStore
) : ViewModel() {

    private val _summary = MutableStateFlow(ServerHealthSummary())
    val summary: StateFlow<ServerHealthSummary> = _summary.asStateFlow()

    private var threshold = UnraidDisplayPreferences.DEFAULT_WARNING_PERCENT
    private var refreshJob: Job? = null
    private var visible = false

    init {
        viewModelScope.launch {
            preferencesStore.preferences.collect { prefs ->
                threshold = prefs.storageWarningPercent
                _summary.update { it.copy(warningThresholdPercent = threshold) }
            }
        }
        viewModelScope.launch {
            settingsDataStore.apiSettings
                .distinctUntilChangedBy { listOf(it.unraidUrl, it.unraidApiKey) }
                .collect { settings ->
                    _summary.value = ServerHealthSummary(isConfigured = settings.isUnraidConfigured, warningThresholdPercent = threshold)
                    if (visible && settings.isUnraidConfigured) startRefreshing()
                    else refreshJob?.cancel()
                }
        }
    }

    fun onVisible() {
        visible = true
        if (_summary.value.hasError) _summary.update { it.copy(hasError = false, isLoading = true) }
        startRefreshing()
    }

    fun onHidden() {
        visible = false
        refreshJob?.cancel()
    }

    /** "Tap to retry". */
    fun retry() {
        _summary.update { it.copy(hasError = false, isLoading = true) }
        startRefreshing(forceImmediate = true)
    }

    private fun startRefreshing(forceImmediate: Boolean = false) {
        if (!_summary.value.isConfigured) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            load(force = forceImmediate || _summary.value.hiddenForConnection)
            while (isActive) {
                delay(REFRESH_INTERVAL_MS)
                load(force = false)
            }
        }
    }

    private suspend fun load(force: Boolean) {
        val result = repository.fetchOverview(forceRefresh = force)
        _summary.value = when (result) {
            is Resource.Success -> result.data?.let { ServerHealthSummary.from(it, threshold) }
                ?: ServerHealthSummary.failure("No data received from server", threshold)
            else -> ServerHealthSummary.failure(result.message ?: "Server unavailable", threshold)
        }
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 30_000L
    }
}
