package com.example.mediamanager.ui.screens.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.SettingsDataStore
import com.example.mediamanager.data.local.datastore.UnraidPreferencesStore
import com.example.mediamanager.data.repository.UnraidRepository
import com.example.mediamanager.domain.model.UnraidContainerState
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidVm
import com.example.mediamanager.domain.model.UnraidVmAction
import com.example.mediamanager.domain.model.UnraidVmCommandResult
import com.example.mediamanager.domain.model.UnraidVmState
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

@HiltViewModel
class ServerViewModel @Inject constructor(
    private val settingsDataStore: SettingsDataStore,
    private val unraidRepository: UnraidRepository,
    private val preferencesStore: UnraidPreferencesStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ServerUiState())
    val uiState: StateFlow<ServerUiState> = _uiState.asStateFlow()

    private var autoRefreshJob: Job? = null
    private var loadingJob: Job? = null
    private var loadGeneration = 0L
    private var serverGeneration = 0L
    private var isScreenActive = false

    init {
        viewModelScope.launch {
            preferencesStore.preferences.collect { prefs -> _uiState.update { it.copy(preferences = prefs) } }
        }
        viewModelScope.launch {
            settingsDataStore.apiSettings
                .distinctUntilChangedBy { listOf(it.unraidUrl, it.unraidApiKey) }
                .collect { settings ->
                    loadingJob?.cancel()
                    ++loadGeneration
                    ++serverGeneration
                    _uiState.update {
                        ServerUiState(settingsLoaded = true, isConfigured = settings.isUnraidConfigured, preferences = it.preferences)
                    }
                    if (settings.isUnraidConfigured && isScreenActive) {
                        refresh(force = false)
                        startAutoRefresh()
                    } else {
                        stopAutoRefresh()
                    }
                }
        }
    }

    /** Called while the screen is visible; refreshes immediately and then every 10 seconds. */
    fun onScreenActive() {
        isScreenActive = true
        if (_uiState.value.isConfigured) {
            if (loadingJob?.isActive != true) {
                refresh(force = false, userInitiated = false)
            }
            startAutoRefresh()
        }
    }

    fun onScreenInactive() {
        isScreenActive = false
        stopAutoRefresh()
    }

    /** Toolbar / pull-to-refresh: bypasses section caches. Silent background polls keep [userInitiated] false. */
    fun refresh(force: Boolean = true, userInitiated: Boolean = force) {
        if (!_uiState.value.isConfigured) return
        loadingJob?.cancel()
        val generation = ++loadGeneration
        loadingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    isManualRefreshing = userInitiated,
                    error = if (userInitiated && it.snapshot == null) null else it.error
                )
            }
            val result = unraidRepository.fetchDetails(forceRefresh = force)
            if (generation != loadGeneration) return@launch
            _uiState.update { state ->
                val data = result.data
                if (result is Resource.Success && data != null) state.updatedWith(data)
                else state.copy(
                    isLoading = false,
                    isManualRefreshing = false,
                    error = result.message ?: "Could not connect to server",
                    pendingForceStop = null
                )
            }
        }
    }

    private fun startAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = viewModelScope.launch {
            while (isActive) {
                // Fast data only; section caches retain slow data.
                delay(REFRESH_INTERVAL_MS)
                if (_uiState.value.isConfigured && loadingJob?.isActive != true) {
                    refresh(force = false, userInitiated = false)
                }
            }
        }
    }

    private fun stopAutoRefresh() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    // MARK: - Containers

    fun startContainer(container: UnraidDockerContainer) = runContainerCommand(container, "started") {
        if (container.state == UnraidContainerState.PAUSED) unraidRepository.resumeContainer(container.id)
        else unraidRepository.startContainer(container.id)
    }

    fun stopContainer(container: UnraidDockerContainer) = runContainerCommand(container, "stopped") {
        unraidRepository.stopContainer(container.id)
    }

    fun restartContainer(container: UnraidDockerContainer) = runContainerCommand(container, "restarted", restarting = true) {
        unraidRepository.restartContainer(container.id)
    }

    private fun runContainerCommand(
        container: UnraidDockerContainer,
        verb: String,
        restarting: Boolean = false,
        action: suspend () -> Resource<Boolean>
    ) {
        val state = _uiState.value
        if (!state.containerStateAvailable || container !in state.containers || container.id in state.busyContainerIds) return
        val generation = serverGeneration
        _uiState.update {
            it.copy(
                busyContainerIds = it.busyContainerIds + container.id,
                restartingContainerIds = if (restarting) it.restartingContainerIds + container.id else it.restartingContainerIds
            )
        }
        // The repository completes the two-step restart on older APIs even if this page closes.
        viewModelScope.launch {
            val result = try {
                action()
            } finally {
                if (generation == serverGeneration) _uiState.update {
                    it.copy(
                        busyContainerIds = it.busyContainerIds - container.id,
                        restartingContainerIds = it.restartingContainerIds - container.id
                    )
                }
            }
            if (generation != serverGeneration) return@launch
            when (result) {
                is Resource.Success -> _uiState.update { it.copy(successMessage = "${container.displayName} $verb") }
                else -> _uiState.update { it.copy(commandError = "${container.displayName}: ${result.message ?: "Command failed"}") }
            }
            if (isScreenActive) refresh(force = false)
        }
    }

    fun showDiagnostics(container: UnraidDockerContainer) {
        _uiState.update { it.copy(selectedContainer = container) }
    }

    fun dismissDiagnostics() {
        _uiState.update { it.copy(selectedContainer = null) }
    }

    // MARK: - VMs

    fun startVm(vm: UnraidVm) =
        runVmCommand(vm, if (vm.state == UnraidVmState.PAUSED) UnraidVmAction.RESUME else UnraidVmAction.START)

    fun stopVm(vm: UnraidVm) = runVmCommand(vm, UnraidVmAction.STOP)
    fun requestForceStop(vm: UnraidVm) {
        _uiState.update { if (it.canForceStop(vm)) it.copy(pendingForceStop = vm) else it }
    }

    fun cancelForceStop() = _uiState.update { it.copy(pendingForceStop = null) }

    fun confirmForceStop(vm: UnraidVm) {
        val state = _uiState.value
        if (state.pendingForceStop != vm) return
        cancelForceStop()
        if (state.canForceStop(vm)) runVmCommand(vm, UnraidVmAction.FORCE_STOP)
    }

    fun restartVm(vm: UnraidVm) = runVmCommand(vm, UnraidVmAction.REBOOT)
    fun pauseVm(vm: UnraidVm) = runVmCommand(vm, UnraidVmAction.PAUSE)
    fun resumeVm(vm: UnraidVm) = runVmCommand(vm, UnraidVmAction.RESUME)

    private fun runVmCommand(vm: UnraidVm, action: UnraidVmAction) {
        val state = _uiState.value
        if (!state.vmStateAvailable || vm !in state.vms || vm.id in state.busyVmIds ||
            !state.capabilities.vmAction(action.field).permitsAttempt) return
        val generation = serverGeneration
        val restarting = action == UnraidVmAction.REBOOT
        _uiState.update {
            it.copy(
                busyVmIds = it.busyVmIds + vm.id,
                restartingVmIds = if (restarting) it.restartingVmIds + vm.id else it.restartingVmIds
            )
        }
        viewModelScope.launch {
            val result = try {
                unraidRepository.vmCommand(vm.id, action)
            } finally {
                if (generation == serverGeneration) {
                    _uiState.update { it.copy(busyVmIds = it.busyVmIds - vm.id, restartingVmIds = it.restartingVmIds - vm.id) }
                }
            }
            if (generation != serverGeneration) return@launch
            when (result) {
                is Resource.Success -> when (val outcome = result.data) {
                    is UnraidVmCommandResult.Unverified ->
                        _uiState.update { it.copy(commandNotice = "${vm.name}: ${outcome.message}") }
                    else -> _uiState.update { it.copy(successMessage = "${vm.name} ${action.verb}") }
                }
                else -> _uiState.update { it.copy(commandError = "${vm.name}: ${result.message ?: "Command failed"}") }
            }
            if (isScreenActive) refresh(force = false)
        }
    }

    fun clearCommandError() = _uiState.update { it.copy(commandError = null) }
    fun clearCommandNotice() = _uiState.update { it.copy(commandNotice = null) }
    fun clearSuccessMessage() = _uiState.update { it.copy(successMessage = null) }

    override fun onCleared() {
        super.onCleared()
        stopAutoRefresh()
    }

    companion object {
        const val REFRESH_INTERVAL_MS = 10_000L
    }
}
