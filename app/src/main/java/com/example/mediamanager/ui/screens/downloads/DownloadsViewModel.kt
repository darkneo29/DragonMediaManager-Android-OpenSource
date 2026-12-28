package com.example.mediamanager.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SabnzbdRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.model.ArrActivityFormatter
import com.example.mediamanager.domain.model.ArrActivityRecord
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.WantedKind
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val sabnzbdRepository: SabnzbdRepository,
    private val settingsRepository: SettingsRepository,
    private val sonarrRepository: SonarrRepository,
    private val radarrRepository: RadarrRepository,
    private val bazarrRepository: BazarrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    private var isVisible = false
    private var isForeground = true
    private val loadedSegments = mutableSetOf<DownloadsSegment>()
    private val segmentJobs = mutableMapOf<DownloadsSegment, Job>()
    private val mutationGroup = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val inFlightMutations = mutableSetOf<String>()
    private var pollJob: Job? = null
    private val queueMutex = Mutex()

    private val isOnScreen: Boolean get() = isVisible && isForeground

    init {
        observeSettings()
        observeSubtitleDataChanges()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.distinctUntilChangedBy {
                listOf(it.sabnzbdUrl, it.sabnzbdApiKey, it.sonarrUrl, it.sonarrApiKey,
                    it.radarrUrl, it.radarrApiKey, it.bazarrUrl, it.bazarrApiKey)
            }.collect { settings ->
                // Queue/history IDs belong to a server: discard state when any server changes.
                cancelAllWork()
                loadedSegments.clear()
                val previous = _uiState.value
                _uiState.value = DownloadsUiState(
                    serverGeneration = previous.serverGeneration + 1,
                    isConfigured = settings.isSabnzbdConfigured,
                    isSonarrConfigured = settings.isSonarrConfigured,
                    isRadarrConfigured = settings.isRadarrConfigured,
                    isBazarrConfigured = settings.isBazarrConfigured,
                    segment = when {
                        settings.isSabnzbdConfigured -> previous.segment
                        previous.segment != DownloadsSegment.ACTIVE && previous.segment != DownloadsSegment.HISTORY -> previous.segment
                        settings.isRadarrConfigured || settings.isSonarrConfigured -> DownloadsSegment.ACTIVITY
                        settings.isBazarrConfigured -> DownloadsSegment.WANTED
                        else -> previous.segment
                    },
                    activitySection = previous.activitySection,
                    wantedKind = if (settings.isRadarrConfigured || settings.isSonarrConfigured) previous.wantedKind else WantedKind.MISSING
                )
                if (isOnScreen) loadInitial()
                updatePolling()
            }
        }
    }

    /**
     * Listen for subtitle downloads from other screens (e.g. MovieDetail, SeriesDetail)
     * and refresh the wanted list so it stays in sync.
     */
    private fun observeSubtitleDataChanges() {
        viewModelScope.launch {
            bazarrRepository.subtitleDataChanged.collect {
                if (isOnScreen && _uiState.value.isBazarrConfigured) {
                    viewModelScope.launch(mutationGroup) { loadSubtitleWantedItems() }
                }
            }
        }
    }

    // region Visibility, segments and polling

    /**
     * Reports whether the Downloads destination is visible and whether the app is in the
     * foreground. Polling follows [DownloadsPollingPolicy].
     */
    fun updateVisibility(isVisible: Boolean, isAppInForeground: Boolean) {
        val wasOnScreen = isOnScreen
        this.isVisible = isVisible
        this.isForeground = isAppInForeground
        if (isOnScreen && !wasOnScreen) {
            if (loadedSegments.isEmpty()) {
                loadInitial()
            } else if (_uiState.value.segment != DownloadsSegment.ACTIVE) {
                loadSegment(_uiState.value.segment, force = true)
            }
        }
        updatePolling()
    }

    fun onScreenActive() = updateVisibility(isVisible = true, isAppInForeground = true)

    fun onScreenInactive() = updateVisibility(isVisible = false, isAppInForeground = isForeground)

    fun openSection(section: String) {
        when (section) {
            "activity", "imports" -> {
                selectActivitySection(if (section == "imports") ActivitySection.HISTORY else ActivitySection.QUEUE)
                selectSegment(DownloadsSegment.ACTIVITY)
            }
            "history" -> selectSegment(DownloadsSegment.HISTORY)
            "wanted", "cutoff" -> {
                selectWantedKind(if (section == "cutoff") WantedKind.CUTOFF_UNMET else WantedKind.MISSING)
                selectSegment(DownloadsSegment.WANTED)
            }
        }
    }

    fun selectSegment(segment: DownloadsSegment) {
        if (_uiState.value.segment == segment) return
        _uiState.update { it.copy(segment = segment) }
        if (isOnScreen && segment != DownloadsSegment.ACTIVE) {
            loadSegment(segment, force = segment in loadedSegments)
        }
        updatePolling()
    }

    fun selectActivitySection(section: ActivitySection) {
        _uiState.update { it.copy(activitySection = section) }
    }

    fun selectWantedKind(kind: WantedKind) {
        _uiState.update { it.copy(wantedKind = kind) }
    }

    /** Refreshes the selected segment (toolbar button / pull-to-refresh / retry). */
    fun refresh() = loadSegment(_uiState.value.segment, force = true)

    private fun updatePolling() {
        val state = _uiState.value
        val shouldPoll = DownloadsPollingPolicy.shouldPoll(
            isViewVisible = isVisible,
            isViewingActiveQueue = state.segment == DownloadsSegment.ACTIVE,
            isAppInForeground = isForeground,
            isSabConfigured = state.isConfigured
        )
        if (state.isLive != shouldPoll) _uiState.update { it.copy(isLive = shouldPoll) }
        if (shouldPoll) {
            if (pollJob?.isActive != true) {
                pollJob = viewModelScope.launch {
                    var isInitialPoll = DownloadsSegment.ACTIVE !in loadedSegments && !_uiState.value.hasLoaded
                    while (isActive) {
                        val succeeded = refreshQueue(showLoading = isInitialPoll)
                        isInitialPoll = false
                        if (succeeded) loadedSegments += DownloadsSegment.ACTIVE
                        delay(DownloadsPollingPolicy.REFRESH_INTERVAL_MS)
                    }
                }
            }
        } else {
            pollJob?.cancel()
            pollJob = null
        }
    }

    /** First visit: load only the active segment; other segments load on selection. */
    private fun loadInitial() {
        val activeSegment = _uiState.value.segment
        // The Active segment's first load comes from the poll loop when SABnzbd is configured.
        if (activeSegment != DownloadsSegment.ACTIVE) {
            loadSegment(activeSegment, force = false)
        }
    }

    private fun loadSegment(segment: DownloadsSegment, force: Boolean) {
        val state = _uiState.value
        if (!state.canRefresh(segment)) return
        if (!force && segment in loadedSegments) return
        if (force) {
            segmentJobs[segment]?.cancel()
        } else if (segmentJobs[segment]?.isActive == true) {
            return
        }
        segmentJobs[segment] = viewModelScope.launch {
            val succeeded = when (segment) {
                DownloadsSegment.ACTIVE -> refreshQueue(showLoading = true)
                DownloadsSegment.ACTIVITY -> loadActivity()
                DownloadsSegment.WANTED -> loadWanted()
                DownloadsSegment.HISTORY -> loadHistory()
            }
            if (succeeded) {
                loadedSegments += segment
            }
            _uiState.update { if (it.hasLoaded) it else it.copy(hasLoaded = true) }
        }
    }

    private fun cancelAllWork() {
        pollJob?.cancel()
        pollJob = null
        segmentJobs.values.forEach { it.cancel() }
        segmentJobs.clear()
        mutationGroup.cancelChildren()
        inFlightMutations.clear()
    }

    // endregion

    // region Loading

    private suspend fun refreshQueue(showLoading: Boolean = false): Boolean {
        if (!_uiState.value.isConfigured) return false
        if (!showLoading && !queueMutex.tryLock()) return false
        if (showLoading) queueMutex.lock()
        var succeeded = false
        try {
            if (showLoading) _uiState.update { it.copy(isLoadingQueue = true) }
            when (val result = sabnzbdRepository.getQueue()) {
                is Resource.Success -> result.data?.let { queue ->
                    succeeded = true
                    _uiState.update { current ->
                        val unchanged = current.downloads == queue.downloads &&
                            current.isPaused == queue.isPaused &&
                            current.speed == queue.speed &&
                            current.speedBytesPerSec == queue.speedBytesPerSec &&
                            current.sizeLeft == queue.sizeLeft &&
                            current.timeLeft == queue.timeLeft &&
                            current.error == null &&
                            current.hasLoaded
                        if (unchanged) current else current.copy(
                            downloads = queue.downloads,
                            isPaused = queue.isPaused,
                            speed = queue.speed,
                            speedBytesPerSec = queue.speedBytesPerSec,
                            sizeLeft = queue.sizeLeft,
                            timeLeft = queue.timeLeft,
                            error = null,
                            hasLoaded = true
                        )
                    }
                }
                is Resource.Error -> {
                    val message = "Failed to load downloads: ${result.message ?: "Queue unavailable"}"
                    _uiState.update { current ->
                        current.copy(error = message, hasLoaded = true)
                    }
                }
                is Resource.Loading -> Unit
            }
        } finally {
            if (showLoading) _uiState.update { it.copy(isLoadingQueue = false) }
            queueMutex.unlock()
        }
        return succeeded
    }

    private suspend fun loadHistory(): Boolean {
        if (!_uiState.value.isConfigured) return false
        _uiState.update { it.copy(isLoadingHistory = true) }
        var succeeded = false
        try {
            when (val result = sabnzbdRepository.getHistory()) {
                is Resource.Success -> {
                    succeeded = true
                    _uiState.update { it.copy(history = result.data.orEmpty(), historyError = null) }
                }
                is Resource.Error -> _uiState.update { it.copy(historyError = result.message ?: "History unavailable") }
                is Resource.Loading -> Unit
            }
        } finally {
            _uiState.update { it.copy(isLoadingHistory = false) }
        }
        return succeeded
    }

    /** Fetch queue, history and blocklist in parallel for both services (iOS refreshActivityData). */
    private suspend fun loadActivity(): Boolean {
        val state = _uiState.value
        if (!state.isArrConfigured) return false
        _uiState.update { it.copy(isLoadingActivity = true) }
        var succeeded = false
        try {
            coroutineScope {
                val queue = async { loadArrQueues() }
                val history = async { loadArrRecords(blocklist = false) }
                val blocklist = async { loadArrRecords(blocklist = true) }
                val queueOk = queue.await()
                val errors = listOfNotNull(history.await(), blocklist.await())
                _uiState.update { it.copy(activityError = errors.takeIf { e -> e.isNotEmpty() }?.joinToString("\n")) }
                succeeded = queueOk && errors.isEmpty()
            }
        } finally {
            _uiState.update { it.copy(isLoadingActivity = false) }
        }
        return succeeded
    }

    private suspend fun loadArrQueues(): Boolean = coroutineScope {
        val previous = _uiState.value.arrQueueItems
        val radarrDeferred = if (_uiState.value.isRadarrConfigured) {
            async { "Radarr" to radarrRepository.getQueueItems() }
        } else null
        val sonarrDeferred = if (_uiState.value.isSonarrConfigured) {
            async { "Sonarr" to sonarrRepository.getQueueItems() }
        } else null
        val results = listOfNotNull(radarrDeferred?.await(), sonarrDeferred?.await())
        val items = mutableListOf<ArrQueueItem>()
        val errors = mutableListOf<String>()
        results.forEach { (service, result) ->
            when (result) {
                is Resource.Success -> items.addAll(result.data.orEmpty())
                is Resource.Error -> {
                    errors.add("$service: ${result.message ?: "Queue unavailable"}")
                    items.addAll(previous.filter { it.service == service })
                }
                is Resource.Loading -> Unit
            }
        }
        _uiState.update { it.copy(arrQueueItems = items, arrQueueError = errors.takeIf { e -> e.isNotEmpty() }?.joinToString("\n")) }
        errors.isEmpty()
    }

    /** Loads merged history or blocklist records; returns an error description, if any. */
    private suspend fun loadArrRecords(blocklist: Boolean): String? = coroutineScope {
        val previous = if (blocklist) _uiState.value.arrBlocklist else _uiState.value.arrHistory
        val radarrDeferred = if (_uiState.value.isRadarrConfigured) {
            async { if (blocklist) radarrRepository.getBlocklist() else radarrRepository.getActivityHistory() }
        } else null
        val sonarrDeferred = if (_uiState.value.isSonarrConfigured) {
            async { if (blocklist) sonarrRepository.getBlocklist() else sonarrRepository.getActivityHistory() }
        } else null

        val radarr = mutableListOf<ArrActivityRecord>()
        val sonarr = mutableListOf<ArrActivityRecord>()
        val errors = mutableListOf<String>()
        val kindLabel = if (blocklist) "blocklist" else "history"

        radarrDeferred?.await()?.let { result ->
            when (result) {
                is Resource.Success -> radarr.addAll(result.data.orEmpty())
                is Resource.Error -> {
                    errors.add("Radarr $kindLabel failed: ${result.message}")
                    radarr.addAll(previous.filter { it.service == "Radarr" })
                }
                is Resource.Loading -> Unit
            }
        }
        sonarrDeferred?.await()?.let { result ->
            when (result) {
                is Resource.Success -> sonarr.addAll(result.data.orEmpty())
                is Resource.Error -> {
                    errors.add("Sonarr $kindLabel failed: ${result.message}")
                    sonarr.addAll(previous.filter { it.service == "Sonarr" })
                }
                is Resource.Loading -> Unit
            }
        }
        val merged = ArrActivityFormatter.mergeByDate(radarr, sonarr)
        _uiState.update { if (blocklist) it.copy(arrBlocklist = merged) else it.copy(arrHistory = merged) }
        errors.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    private suspend fun loadWanted(): Boolean {
        _uiState.update { it.copy(isLoadingWanted = true) }
        var succeeded = false
        try {
            coroutineScope {
                val wanted = async { if (_uiState.value.isArrConfigured) loadWantedItems() else true }
                val subtitles = async { if (_uiState.value.isBazarrConfigured) loadSubtitleWantedItems() else true }
                succeeded = wanted.await() && subtitles.await()
            }
        } finally {
            _uiState.update { it.copy(isLoadingWanted = false) }
        }
        return succeeded
    }

    private suspend fun loadWantedItems(): Boolean = coroutineScope {
        val previous = _uiState.value.wantedItems
        val requests = buildList {
            if (_uiState.value.isRadarrConfigured) {
                add(async { Triple("Radarr", WantedKind.MISSING, radarrRepository.getWantedMissing()) })
                add(async { Triple("Radarr", WantedKind.CUTOFF_UNMET, radarrRepository.getWantedCutoff()) })
            }
            if (_uiState.value.isSonarrConfigured) {
                add(async { Triple("Sonarr", WantedKind.MISSING, sonarrRepository.getWantedMissing()) })
                add(async { Triple("Sonarr", WantedKind.CUTOFF_UNMET, sonarrRepository.getWantedCutoff()) })
            }
        }
        val items = mutableListOf<WantedItem>()
        val errors = mutableListOf<String>()
        requests.awaitAll().forEach { (service, kind, result) ->
            when (result) {
                is Resource.Success -> items.addAll(result.data.orEmpty())
                is Resource.Error -> {
                    errors.add("$service: ${result.message ?: "Wanted items unavailable"}")
                    items.addAll(previous.filter {
                        it.kind == kind && ((service == "Radarr") == (it is WantedItem.Movie))
                    })
                }
                is Resource.Loading -> Unit
            }
        }
        _uiState.update {
            it.copy(
                wantedItems = items.distinctBy { item -> Triple(item::class, item.id, item.kind) },
                wantedError = errors.takeIf { e -> e.isNotEmpty() }?.distinct()?.joinToString("\n")
            )
        }
        errors.isEmpty()
    }

    private suspend fun loadSubtitleWantedItems(): Boolean = coroutineScope {
        val previous = _uiState.value.subtitleWantedItems
        val moviesDeferred = async { bazarrRepository.getWantedMovies() }
        val episodesDeferred = async { bazarrRepository.getWantedEpisodes() }
        val movies = moviesDeferred.await()
        val episodes = episodesDeferred.await()

        val subtitleItems = mutableListOf<BazarrWantedItem>()
        val errors = mutableListOf<String>()
        var total = 0

        when (movies) {
            is Resource.Success -> {
                subtitleItems.addAll(movies.data?.items ?: emptyList())
                total += movies.data?.total ?: 0
            }
            is Resource.Error -> {
                errors.add(movies.message ?: "Failed to load wanted movies")
                subtitleItems.addAll(previous.filterIsInstance<BazarrWantedItem.Movie>())
            }
            is Resource.Loading -> {}
        }
        when (episodes) {
            is Resource.Success -> {
                subtitleItems.addAll(episodes.data?.items ?: emptyList())
                total += episodes.data?.total ?: 0
            }
            is Resource.Error -> {
                errors.add(episodes.message ?: "Failed to load wanted episodes")
                subtitleItems.addAll(previous.filterIsInstance<BazarrWantedItem.Episode>())
            }
            is Resource.Loading -> {}
        }

        _uiState.update {
            it.copy(
                subtitleWantedItems = subtitleItems,
                subtitleWantedTotal = if (errors.isEmpty()) total else maxOf(total, it.subtitleWantedTotal),
                subtitleError = if (errors.isNotEmpty()) errors.joinToString("; ") else null
            )
        }
        errors.isEmpty()
    }

    // endregion

    // region Actions

    private fun postMessage(message: String?, isError: Boolean) {
        if (!message.isNullOrBlank()) _uiState.update { it.copy(actionMessage = message, actionIsError = isError) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null, actionIsError = false) }
    }

    /** Runs a SABnzbd queue command, then refreshes the queue. */
    private fun queueCommand(
        mutationKey: String,
        failure: String,
        guardQueue: Boolean = false,
        command: suspend () -> Resource<Boolean>
    ) {
        if (!_uiState.value.isConfigured) return
        if (guardQueue && _uiState.value.isUpdatingQueue) return
        if (!inFlightMutations.add(mutationKey)) return
        viewModelScope.launch(mutationGroup) {
            if (guardQueue) _uiState.update { it.copy(isUpdatingQueue = true) }
            try {
                when (val result = command()) {
                    is Resource.Success -> refreshQueue(showLoading = false)
                    is Resource.Error -> postMessage(result.message ?: failure, isError = true)
                    is Resource.Loading -> Unit
                }
            } finally {
                if (guardQueue) _uiState.update { it.copy(isUpdatingQueue = false) }
                inFlightMutations.remove(mutationKey)
            }
        }
    }

    fun toggleQueuePause() {
        val paused = _uiState.value.isPaused
        queueCommand("queue_toggle", "Failed to update queue", guardQueue = true) {
            if (paused) sabnzbdRepository.resumeQueue() else sabnzbdRepository.pauseQueue()
        }
    }

    /** iOS Speed Limit menu: 100/75/50/25 % of the configured maximum. */
    fun setSpeedLimit(percent: Int) {
        if (!_uiState.value.isConfigured || _uiState.value.isUpdatingQueue) return
        if (!inFlightMutations.add("speed_limit")) return
        viewModelScope.launch(mutationGroup) {
            _uiState.update { it.copy(isUpdatingQueue = true) }
            try {
                when (val result = sabnzbdRepository.setSpeedLimit(percent)) {
                    is Resource.Success -> {
                        postMessage("Speed limit set to $percent% of maximum", isError = false)
                        refreshQueue(showLoading = false)
                    }
                    is Resource.Error -> postMessage(result.message ?: "Failed to update speed limit", isError = true)
                    is Resource.Loading -> Unit
                }
            } finally {
                _uiState.update { it.copy(isUpdatingQueue = false) }
                inFlightMutations.remove("speed_limit")
            }
        }
    }

    fun pauseDownload(nzoId: String) =
        queueCommand("dl_$nzoId", "Failed to update download") { sabnzbdRepository.pauseDownload(nzoId) }

    fun resumeDownload(nzoId: String) =
        queueCommand("dl_$nzoId", "Failed to update download") { sabnzbdRepository.resumeDownload(nzoId) }

    fun deleteDownload(nzoId: String, deleteFiles: Boolean) =
        queueCommand("dl_$nzoId", "Failed to delete download") { sabnzbdRepository.deleteDownload(nzoId, deleteFiles = deleteFiles) }

    fun deleteHistoryItem(nzoId: String) {
        if (!_uiState.value.isConfigured) return
        val key = "hist_del_$nzoId"
        if (!inFlightMutations.add(key)) return
        viewModelScope.launch(mutationGroup) {
            try {
                when (val result = sabnzbdRepository.deleteHistoryItem(nzoId)) {
                    is Resource.Success -> {
                        _uiState.update { it.copy(history = it.history.filterNot { item -> item.id == nzoId }) }
                        loadHistory()
                    }
                    is Resource.Error -> postMessage(result.message ?: "Failed to delete history item", isError = true)
                    is Resource.Loading -> Unit
                }
            } finally {
                inFlightMutations.remove(key)
            }
        }
    }

    fun clearHistory() {
        if (!_uiState.value.isConfigured) return
        if (!inFlightMutations.add("hist_clear")) return
        viewModelScope.launch(mutationGroup) {
            try {
                when (val result = sabnzbdRepository.clearHistory()) {
                    is Resource.Success -> {
                        postMessage("Download history cleared", isError = false)
                        loadHistory()
                    }
                    is Resource.Error -> postMessage(result.message ?: "Failed to clear history", isError = true)
                    is Resource.Loading -> Unit
                }
            } finally {
                inFlightMutations.remove("hist_clear")
            }
        }
    }

    fun removeArrQueueItem(item: ArrQueueItem, blocklist: Boolean) {
        val key = "arr_q_${item.service}_${item.id}"
        if (!inFlightMutations.add(key)) return
        viewModelScope.launch(mutationGroup) {
            try {
                val result = when (item.service) {
                    "Radarr" -> radarrRepository.removeQueueItem(item.id, blocklist)
                    else -> sonarrRepository.removeQueueItem(item.id, blocklist)
                }
                when (result) {
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(arrQueueItems = it.arrQueueItems.filterNot { q -> q.service == item.service && q.id == item.id })
                        }
                        postMessage(if (blocklist) "Removed and blocked release" else "Removed from queue", isError = false)
                        loadArrQueues()
                        if (blocklist) loadArrRecords(blocklist = true)
                    }
                    is Resource.Error -> postMessage(
                        "Could not remove ${item.service} item: ${result.message ?: "unknown error"}", isError = true
                    )
                    is Resource.Loading -> Unit
                }
            } finally {
                inFlightMutations.remove(key)
            }
        }
    }

    fun deleteBlocklistItem(record: ArrActivityRecord) {
        val key = "arr_bl_${record.service}_${record.id}"
        if (!inFlightMutations.add(key)) return
        viewModelScope.launch(mutationGroup) {
            try {
                val result = when (record.service) {
                    "Radarr" -> radarrRepository.deleteBlocklistItem(record.id)
                    else -> sonarrRepository.deleteBlocklistItem(record.id)
                }
                when (result) {
                    is Resource.Success -> {
                        _uiState.update {
                            it.copy(arrBlocklist = it.arrBlocklist.filterNot { r -> r.service == record.service && r.id == record.id })
                        }
                        postMessage("Removed from blocklist", isError = false)
                    }
                    is Resource.Error -> postMessage(
                        "Could not clear blocklist item: ${result.message ?: "unknown error"}", isError = true
                    )
                    is Resource.Loading -> Unit
                }
            } finally {
                inFlightMutations.remove(key)
            }
        }
    }

    fun searchWantedItem(item: WantedItem) {
        val key = item.wantedKey
        if (key in _uiState.value.searchingWantedKeys) return
        _uiState.update { it.copy(searchingWantedKeys = it.searchingWantedKeys + key) }
        viewModelScope.launch(mutationGroup) {
            try {
                runWantedSearch(item)
            } finally {
                _uiState.update { it.copy(searchingWantedKeys = it.searchingWantedKeys - key) }
            }
        }
    }

    private suspend fun runWantedSearch(item: WantedItem) {
        run {
            val (message, isError) = when (item) {
                is WantedItem.Movie -> when {
                    !_uiState.value.isRadarrConfigured -> "Radarr is not configured." to true
                    else -> when (val result = radarrRepository.searchMovie(item.id)) {
                        is Resource.Success -> "Search triggered for ${item.movieTitle}." to false
                        is Resource.Error -> (result.message ?: "Could not search for movie.") to true
                        is Resource.Loading -> null to false
                    }
                }
                is WantedItem.Episode -> when {
                    !_uiState.value.isSonarrConfigured -> "Sonarr is not configured." to true
                    else -> when (val result = sonarrRepository.searchEpisodeCommand(listOf(item.id))) {
                        is Resource.Success -> "Search triggered for ${item.seriesTitle}." to false
                        is Resource.Error -> (result.message ?: "Could not search for episode.") to true
                        is Resource.Loading -> null to false
                    }
                }
            }
            postMessage(message, isError)
        }
    }

    fun downloadSubtitleWantedItem(item: BazarrWantedItem) {
        val key = when (item) {
            is BazarrWantedItem.Movie -> "sub_movie_${item.radarrId}"
            is BazarrWantedItem.Episode -> "sub_ep_${item.sonarrEpisodeId}"
        }
        if (!inFlightMutations.add(key)) return
        viewModelScope.launch(mutationGroup) {
            try {
                if (!_uiState.value.isBazarrConfigured) {
                    postMessage("Bazarr is not configured.", isError = true)
                    return@launch
                }

                val missing = item.missingSubtitles
                if (missing.isEmpty()) {
                    postMessage("No missing subtitles for this item.", isError = false)
                    return@launch
                }

                var successCount = 0
                var failureCount = 0

                missing.forEach { language ->
                    val result = when (item) {
                        is BazarrWantedItem.Movie -> bazarrRepository.downloadMovieSubtitle(
                            radarrId = item.radarrId,
                            languageCode2 = language.code2,
                            forced = language.forced,
                            hi = language.hi
                        )
                        is BazarrWantedItem.Episode -> bazarrRepository.downloadEpisodeSubtitle(
                            seriesId = item.sonarrSeriesId,
                            episodeId = item.sonarrEpisodeId,
                            languageCode2 = language.code2,
                            forced = language.forced,
                            hi = language.hi
                        )
                    }
                    if (result is Resource.Success) successCount++ else failureCount++
                }

                val message = buildString {
                    if (successCount > 0) {
                        append("Queued $successCount subtitle download")
                        if (successCount > 1) append("s")
                    }
                    if (failureCount > 0) {
                        if (isNotEmpty()) append(". ")
                        append("$failureCount failed")
                    }
                    if (isEmpty()) append("No subtitle downloads queued.")
                }
                postMessage(message, isError = failureCount > 0 && successCount == 0)

                loadSubtitleWantedItems()
            } finally {
                inFlightMutations.remove(key)
            }
        }
    }

    // endregion

    override fun onCleared() {
        super.onCleared()
        cancelAllWork()
    }
}
