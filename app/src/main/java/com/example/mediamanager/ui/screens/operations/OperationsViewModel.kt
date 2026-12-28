package com.example.mediamanager.ui.screens.operations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.alerts.AlertWorkScheduler
import com.example.mediamanager.data.repository.OperationsRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.actions.AutomationAuditEntry
import com.example.mediamanager.domain.model.AlertRule
import com.example.mediamanager.domain.model.OperationAction
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.OperationsSnapshot
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OperationsUiState(
    val snapshot: OperationsSnapshot = OperationsSnapshot(),
    val preferences: OperationsPreferences = OperationsPreferences(),
    val history: List<OperationsHistoryEntry> = emptyList(),
    val automationEntries: List<AutomationAuditEntry> = emptyList(),
    val alertsEnabled: Boolean = false,
    val isLoading: Boolean = true,
    val actionInProgress: String? = null,
    val message: String? = null
)

@HiltViewModel
class OperationsViewModel @Inject constructor(
    private val operationsRepository: OperationsRepository,
    private val settingsRepository: SettingsRepository,
    private val alertWorkScheduler: AlertWorkScheduler
) : ViewModel() {
    private val _uiState = MutableStateFlow(OperationsUiState())
    val uiState: StateFlow<OperationsUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                operationsRepository.preferences,
                operationsRepository.history,
                operationsRepository.automationEntries,
                settingsRepository.settings
            ) { preferences, history, automation, settings ->
                PersistentOperationsState(preferences, history, automation, settings.alertsEnabled)
            }.collect { persistent ->
                _uiState.update {
                    it.copy(
                        preferences = persistent.preferences,
                        history = persistent.history,
                        automationEntries = persistent.automation,
                        alertsEnabled = persistent.alertsEnabled
                    )
                }
            }
        }
        refresh()
    }

    fun refresh() = refresh(clearMessage = true)

    fun refresh(clearMessage: Boolean) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    message = if (clearMessage) null else it.message
                )
            }
            try {
                val snapshot = operationsRepository.refresh()
                _uiState.update { it.copy(snapshot = snapshot, isLoading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        message = e.message ?: "Unable to refresh Operations Center."
                    )
                }
            }
        }
    }

    fun execute(issueId: String, action: OperationAction) {
        if (_uiState.value.actionInProgress != null) return
        val key = "$issueId:${action.type}"
        _uiState.update { it.copy(actionInProgress = key, message = null) }
        viewModelScope.launch {
            val result = try {
                operationsRepository.execute(action)
            } catch (e: CancellationException) {
                _uiState.update { it.copy(actionInProgress = null) }
                throw e
            } catch (e: Exception) {
                Resource.Error(e.message ?: "${action.label} failed.")
            }
            _uiState.update {
                it.copy(
                    actionInProgress = null,
                    message = if (result is Resource.Success) {
                        "${action.label} completed."
                    } else {
                        result.message ?: "${action.label} failed."
                    }
                )
            }
            if (result is Resource.Success) refresh(clearMessage = false)
        }
    }

    fun updateRule(rule: AlertRule) {
        viewModelScope.launch { operationsRepository.updateRule(rule) }
    }

    fun updateQuietHours(enabled: Boolean, start: Int, end: Int, allowCritical: Boolean) {
        viewModelScope.launch {
            operationsRepository.updateQuietHours(enabled, start, end, allowCritical)
        }
    }

    fun updateAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateAlertsEnabled(enabled)
            if (enabled) alertWorkScheduler.schedule() else alertWorkScheduler.cancel()
        }
    }

    fun clearHistory() {
        viewModelScope.launch { operationsRepository.clearHistory() }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    private data class PersistentOperationsState(
        val preferences: OperationsPreferences,
        val history: List<OperationsHistoryEntry>,
        val automation: List<AutomationAuditEntry>,
        val alertsEnabled: Boolean
    )
}
