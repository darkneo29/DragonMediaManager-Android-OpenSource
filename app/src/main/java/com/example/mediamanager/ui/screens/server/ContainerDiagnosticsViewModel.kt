package com.example.mediamanager.ui.screens.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.remote.api.UnraidGraphQLClient
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.UnraidContainerLogs
import com.example.mediamanager.domain.model.UnraidContainerStats
import com.example.mediamanager.domain.model.UnraidSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ContainerDiagnosticsUiState(
    val logs: UnraidSection<UnraidContainerLogs> = UnraidSection(),
    val isRefreshingLogs: Boolean = false,
    val stats: UnraidContainerStats? = null,
    val statsError: String? = null,
    val statsUpdatedAt: Long? = null
)

/** Live stats (websocket subscription) and recent logs for one container (iOS `UnraidContainerDiagnosticsView`). */
@HiltViewModel
class ContainerDiagnosticsViewModel @Inject constructor(
    private val repository: UnraidRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ContainerDiagnosticsUiState())
    val uiState: StateFlow<ContainerDiagnosticsUiState> = _uiState.asStateFlow()

    private var containerId: String? = null
    private var logsJob: Job? = null
    private var statsJob: Job? = null

    /** Starts (or restarts) logs and stats for [id]; call when the sheet becomes visible. */
    fun start(id: String) {
        if (containerId != id) {
            stop()
            containerId = id
        }
        refresh()
    }

    /** Stops the stats stream, e.g. while the app is in the background. */
    fun stop() {
        logsJob?.cancel()
        statsJob?.cancel()
        containerId = null
        _uiState.value = ContainerDiagnosticsUiState()
    }

    fun refresh() {
        val id = containerId ?: return
        loadLogs(id)
        // Refreshing the log tail must not interrupt a healthy live subscription.
        if (statsJob?.isActive != true || _uiState.value.statsError != null) receiveStats(id)
    }

    private fun loadLogs(id: String) {
        logsJob?.cancel()
        logsJob = viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingLogs = true) }
            val result = repository.fetchContainerLogs(id, forceRefresh = true)
            if (isActive && id == containerId) {
                _uiState.update { it.copy(logs = result, isRefreshingLogs = false) }
            }
        }
    }

    private fun receiveStats(id: String) {
        statsJob?.cancel()
        statsJob = viewModelScope.launch {
            _uiState.update { it.copy(statsError = null) }
            for (attempt in 0 until 3) {
                try {
                    repository.containerStats(id).collect { value ->
                        if (!isActive || id != containerId) return@collect
                        _uiState.update {
                            it.copy(stats = value, statsUpdatedAt = System.currentTimeMillis(), statsError = null)
                        }
                    }
                    if (!isActive || id != containerId) return@launch
                    _uiState.update { it.copy(statsError = "The server ended the metrics stream. Refresh to reconnect.") }
                    return@launch
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (!isActive || id != containerId) return@launch
                    _uiState.update { it.copy(statsError = e.message ?: "Metrics unavailable") }
                    if (attempt >= 2 || !UnraidGraphQLClient.shouldRetryRead(e)) return@launch
                    delay(2_000L shl attempt)
                }
            }
        }
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
