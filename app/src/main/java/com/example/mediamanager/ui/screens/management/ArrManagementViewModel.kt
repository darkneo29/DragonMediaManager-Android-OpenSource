package com.example.mediamanager.ui.screens.management

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.ServiceInstance
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.model.ArrService
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ConfigKind
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class ArrManagementUiState(
    val isLoading: Boolean = true,
    val isWorking: Boolean = false,
    val collections: List<RadarrCollection> = emptyList(),
    val imports: List<ManualImportItem> = emptyList(),
    val selectedImportPaths: Set<String> = emptySet(),
    val importService: ArrService = ArrService.RADARR,
    val importFolder: String = "",
    val indexers: List<ArrServiceConfig> = emptyList(),
    val downloadClients: List<ArrServiceConfig> = emptyList(),
    val configService: ArrService = ArrService.RADARR,
    val radarrInstances: List<ServiceInstance> = emptyList(),
    val sonarrInstances: List<ServiceInstance> = emptyList(),
    val activeRadarrInstanceId: String = "",
    val activeSonarrInstanceId: String = "",
    val message: String? = null,
    val error: String? = null
)

@HiltViewModel
class ArrManagementViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(ArrManagementUiState())
    val uiState: StateFlow<ArrManagementUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null

    init { refresh() }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val settings = settingsRepository.getCurrentSettings()
            val radarrInstances = settings.radarrInstances.ifEmpty {
                if (settings.isRadarrConfigured) listOf(
                    ServiceInstance("legacy-radarr", "Radarr", settings.radarrUrl, settings.radarrApiKey)
                ) else emptyList()
            }
            val sonarrInstances = settings.sonarrInstances.ifEmpty {
                if (settings.isSonarrConfigured) listOf(
                    ServiceInstance("legacy-sonarr", "Sonarr", settings.sonarrUrl, settings.sonarrApiKey)
                ) else emptyList()
            }
            _uiState.update {
                it.copy(
                    radarrInstances = radarrInstances,
                    sonarrInstances = sonarrInstances,
                    activeRadarrInstanceId = settings.activeRadarrInstanceId.ifBlank {
                        radarrInstances.firstOrNull()?.id.orEmpty()
                    },
                    activeSonarrInstanceId = settings.activeSonarrInstanceId.ifBlank {
                        sonarrInstances.firstOrNull()?.id.orEmpty()
                    }
                )
            }

            val collectionsRequest = async { if (settings.isRadarrConfigured) radarrRepository.getCollections() else null }
            val radarrIndexersRequest = async { if (settings.isRadarrConfigured) radarrRepository.getIndexers() else null }
            val sonarrIndexersRequest = async { if (settings.isSonarrConfigured) sonarrRepository.getIndexers() else null }
            val radarrClientsRequest = async { if (settings.isRadarrConfigured) radarrRepository.getDownloadClients() else null }
            val sonarrClientsRequest = async { if (settings.isSonarrConfigured) sonarrRepository.getDownloadClients() else null }
            val collections = collectionsRequest.await()
            val radarrIndexers = radarrIndexersRequest.await()
            val sonarrIndexers = sonarrIndexersRequest.await()
            val radarrClients = radarrClientsRequest.await()
            val sonarrClients = sonarrClientsRequest.await()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    collections = collections.dataOrEmpty(),
                    indexers = radarrIndexers.dataOrEmpty() + sonarrIndexers.dataOrEmpty(),
                    downloadClients = radarrClients.dataOrEmpty() + sonarrClients.dataOrEmpty(),
                    error = listOfNotNull(
                        collections.errorOrNull(), radarrIndexers.errorOrNull(), sonarrIndexers.errorOrNull(),
                        radarrClients.errorOrNull(), sonarrClients.errorOrNull()
                    ).firstOrNull()
                )
            }
        }
    }

    fun setImportService(service: ArrService) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(importService = service, imports = emptyList(), selectedImportPaths = emptySet()) }
    }

    fun setConfigService(service: ArrService) = _uiState.update { it.copy(configService = service) }
    fun setImportFolder(folder: String) = _uiState.update { it.copy(importFolder = folder) }

    fun scanImportFolder() {
        if (_uiState.value.isWorking) return
        val state = _uiState.value
        _uiState.update { it.copy(isWorking = true, error = null, imports = emptyList()) }
        viewModelScope.launch {
            try {
                val result = if (state.importService == ArrService.RADARR) {
                    radarrRepository.getManualImports(state.importFolder)
                } else sonarrRepository.getManualImports(state.importFolder)
                when (result) {
                    is Resource.Success -> _uiState.update {
                        it.copy(imports = result.data.orEmpty(), selectedImportPaths = emptySet())
                    }
                    is Resource.Error -> _uiState.update { it.copy(error = result.message) }
                    else -> Unit
                }
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    fun toggleImport(path: String) = _uiState.update { state ->
        state.copy(selectedImportPaths = state.selectedImportPaths.toMutableSet().apply {
            if (!add(path)) remove(path)
        })
    }

    fun importSelected() {
        val state = _uiState.value
        if (state.isWorking || state.selectedImportPaths.isEmpty()) return
        val selectedPaths = state.selectedImportPaths.toList()
        _uiState.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            try {
                val result = if (state.importService == ArrService.RADARR) {
                    radarrRepository.importManually(selectedPaths)
                } else sonarrRepository.importManually(selectedPaths)
                if (result is Resource.Success) {
                    _uiState.update { it.copy(imports = emptyList(), selectedImportPaths = emptySet(), message = "Import queued") }
                } else {
                    _uiState.update { it.copy(error = (result as? Resource.Error)?.message) }
                }
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    fun updateCollection(collection: RadarrCollection) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            try {
                when (val result = radarrRepository.updateCollection(collection)) {
                    is Resource.Success -> _uiState.update { state ->
                        state.copy(
                            collections = state.collections.map { if (it.id == collection.id) collection else it },
                            message = "${collection.title} updated"
                        )
                    }
                    is Resource.Error -> _uiState.update { it.copy(error = result.message) }
                    else -> Unit
                }
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    fun updateConfig(config: ArrServiceConfig, enabled: Boolean = config.enabled, priority: Int = config.priority) {
        viewModelScope.launch {
            val repositoryResult = when (config.service) {
                ArrService.RADARR -> if (config.kind == ConfigKind.INDEXER) {
                    radarrRepository.updateIndexer(config.id, enabled, priority)
                } else radarrRepository.updateDownloadClient(config.id, enabled, priority)
                ArrService.SONARR -> if (config.kind == ConfigKind.INDEXER) {
                    sonarrRepository.updateIndexer(config.id, enabled, priority)
                } else sonarrRepository.updateDownloadClient(config.id, enabled, priority)
            }
            if (repositoryResult is Resource.Success) {
                _uiState.update { state ->
                    val update: (List<ArrServiceConfig>) -> List<ArrServiceConfig> = { list ->
                        list.map {
                            if (it.service == config.service && it.kind == config.kind && it.id == config.id) {
                                it.copy(enabled = enabled, priority = priority.coerceAtLeast(1))
                            } else it
                        }
                    }
                    if (config.kind == ConfigKind.INDEXER) state.copy(indexers = update(state.indexers))
                    else state.copy(downloadClients = update(state.downloadClients))
                }
            } else _uiState.update { it.copy(error = (repositoryResult as? Resource.Error)?.message) }
        }
    }

    fun testAll(kind: ConfigKind, service: ArrService) {
        if (_uiState.value.isWorking) return
        _uiState.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            try {
                val result = when (service) {
                    ArrService.RADARR -> if (kind == ConfigKind.INDEXER) radarrRepository.testAllIndexers()
                        else radarrRepository.testAllDownloadClients()
                    ArrService.SONARR -> if (kind == ConfigKind.INDEXER) sonarrRepository.testAllIndexers()
                        else sonarrRepository.testAllDownloadClients()
                }
                _uiState.update {
                    if (result is Resource.Success) it.copy(message = "${service.label} tests queued")
                    else it.copy(error = (result as? Resource.Error)?.message)
                }
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    fun saveInstance(service: ArrService, id: String?, name: String, url: String, apiKey: String) {
        if (_uiState.value.isWorking) return
        if (name.isBlank() || url.isBlank() || apiKey.isBlank()) {
            _uiState.update { it.copy(error = "Name, URL, and API key are required") }
            return
        }
        _uiState.update { it.copy(isWorking = true, error = null) }
        viewModelScope.launch {
            try {
                val test = if (service == ArrService.RADARR) radarrRepository.testConnection(url, apiKey)
                    else sonarrRepository.testConnection(url, apiKey)
                if (test !is Resource.Success) {
                    _uiState.update { it.copy(error = (test as? Resource.Error)?.message ?: "Connection failed") }
                    return@launch
                }
                val instance = ServiceInstance(id ?: UUID.randomUUID().toString(), name.trim(), url.trim(), apiKey.trim())
                val state = _uiState.value
                if (service == ArrService.RADARR) {
                    val list = state.radarrInstances.filterNot { it.id == instance.id } + instance
                    val activeId = state.activeRadarrInstanceId.ifBlank { instance.id }
                    settingsRepository.updateRadarrInstances(list, activeId)
                } else {
                    val list = state.sonarrInstances.filterNot { it.id == instance.id } + instance
                    val activeId = state.activeSonarrInstanceId.ifBlank { instance.id }
                    settingsRepository.updateSonarrInstances(list, activeId)
                }
                _uiState.update { it.copy(message = "$name saved") }
                refresh()
            } finally {
                _uiState.update { it.copy(isWorking = false) }
            }
        }
    }

    fun selectInstance(service: ArrService, id: String) {
        viewModelScope.launch {
            val state = _uiState.value
            if (service == ArrService.RADARR) settingsRepository.updateRadarrInstances(state.radarrInstances, id)
            else settingsRepository.updateSonarrInstances(state.sonarrInstances, id)
            _uiState.update { it.copy(message = "Active ${service.label} changed", imports = emptyList(), selectedImportPaths = emptySet()) }
            refresh()
        }
    }

    fun deleteInstance(service: ArrService, id: String) {
        viewModelScope.launch {
            val state = _uiState.value
            if (service == ArrService.RADARR) {
                val list = state.radarrInstances.filterNot { it.id == id }
                settingsRepository.updateRadarrInstances(list, state.activeRadarrInstanceId.takeIf { active -> list.any { it.id == active } } ?: list.firstOrNull()?.id.orEmpty())
            } else {
                val list = state.sonarrInstances.filterNot { it.id == id }
                settingsRepository.updateSonarrInstances(list, state.activeSonarrInstanceId.takeIf { active -> list.any { it.id == active } } ?: list.firstOrNull()?.id.orEmpty())
            }
            refresh()
        }
    }

    fun clearNotice() = _uiState.update { it.copy(message = null, error = null) }

    private fun <T> Resource<List<T>>?.dataOrEmpty(): List<T> =
        (this as? Resource.Success<List<T>>)?.data.orEmpty()

    private fun Resource<*>?.errorOrNull(): String? = (this as? Resource.Error)?.message
}
