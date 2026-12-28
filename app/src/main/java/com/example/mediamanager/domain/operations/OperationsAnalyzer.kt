package com.example.mediamanager.domain.operations

import com.example.mediamanager.domain.actions.AutomationAuditEntry
import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.ArrHealthWarning
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ArrUpdateStatus
import com.example.mediamanager.domain.model.ContainerState
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.domain.model.OperationAction
import com.example.mediamanager.domain.model.OperationActionType
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.QueueProgressState
import com.example.mediamanager.domain.model.ServerStatus

object OperationsAnalyzer {
    data class QueueAnalysis(
        val issues: List<OperationsIssue>,
        val progress: Map<String, QueueProgressState>
    )

    fun analyzeArrQueue(
        service: String,
        items: List<ArrQueueItem>,
        preferences: OperationsPreferences,
        runtime: AlertRuntimeState,
        now: Long
    ): QueueAnalysis {
        val issues = mutableListOf<OperationsIssue>()
        val progress = runtime.queueProgress.toMutableMap()
        val activeKeys = mutableSetOf<String>()

        items.forEach { item ->
            val key = "${service.lowercase()}:${item.id}"
            activeKeys += key
            val status = "${item.status} ${item.trackedStatus}".lowercase()
            val failed = FAILURE_WORDS.any(status::contains)
            if (failed) {
                val mediaId = if (service.equals("Sonarr", true)) {
                    item.episodeId ?: item.seriesId
                } else {
                    item.movieId
                }
                val detailRoute = when {
                    item.movieId != null -> "movies/movie/${item.movieId}"
                    item.seriesId != null -> "tvshows/series/${item.seriesId}"
                    else -> "downloads"
                }
                val actions = buildList {
                    add(
                        OperationAction(
                            type = OperationActionType.BLOCKLIST,
                            label = "Blocklist & search",
                            service = service,
                            queueId = item.id,
                            mediaId = mediaId
                        )
                    )
                    add(OperationAction(OperationActionType.OPEN_DETAIL, "Open detail", route = detailRoute))
                }
                issues += OperationsIssue(
                    id = "queue-failed-$key",
                    type = AlertType.DOWNLOAD_FAILURE,
                    severity = preferences.rule(AlertType.DOWNLOAD_FAILURE).severity,
                    title = "${service} import needs attention",
                    message = item.title.ifBlank { "Queue item ${item.id}" } +
                        item.trackedStatus.takeIf(String::isNotBlank)?.let { " - $it" }.orEmpty(),
                    service = service,
                    detectedAtMillis = now,
                    actions = actions
                )
            }

            val previous = progress[key]
            val isActive = !failed && !status.contains("paused") && item.sizeLeft > 0
            val observed = when {
                !isActive -> QueueProgressState(item.sizeLeft, now)
                previous == null || previous.remainingBytes != item.sizeLeft -> QueueProgressState(item.sizeLeft, now)
                else -> previous
            }
            progress[key] = observed

            val stallMinutes = (now - observed.observedAtMillis) / 60_000L
            val threshold = preferences.rule(AlertType.DOWNLOAD_STALLED).threshold
            if (isActive && stallMinutes >= threshold) {
                issues += OperationsIssue(
                    id = "queue-stalled-$key",
                    type = AlertType.DOWNLOAD_STALLED,
                    severity = preferences.rule(AlertType.DOWNLOAD_STALLED).severity,
                    title = "${service} download appears stalled",
                    message = "${item.title} has not progressed for ${stallMinutes} minutes.",
                    service = service,
                    detectedAtMillis = now,
                    value = stallMinutes.toInt(),
                    actions = listOf(
                        OperationAction(OperationActionType.OPEN_DETAIL, "Open queue", route = "downloads")
                    )
                )
            }
        }

        progress.keys.filter { key -> key.startsWith("${service.lowercase()}:") && key !in activeKeys }
            .forEach(progress::remove)
        return QueueAnalysis(issues, progress)
    }

    fun analyzeSabQueue(
        downloads: List<Download>,
        failedHistory: List<HistoryItem>,
        preferences: OperationsPreferences,
        runtime: AlertRuntimeState,
        now: Long
    ): QueueAnalysis {
        val issues = mutableListOf<OperationsIssue>()
        val progress = runtime.queueProgress.toMutableMap()
        val activeKeys = mutableSetOf<String>()

        downloads.forEach { download ->
            val key = "sabnzbd:${download.id}"
            activeKeys += key
            if (download.status == DownloadStatus.FAILED) {
                issues += OperationsIssue(
                    id = "sab-failed-${download.id}",
                    type = AlertType.DOWNLOAD_FAILURE,
                    severity = preferences.rule(AlertType.DOWNLOAD_FAILURE).severity,
                    title = "SABnzbd download failed",
                    message = download.name,
                    service = "SABnzbd",
                    detectedAtMillis = now,
                    actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open downloads", route = "downloads"))
                )
            }

            val remaining = ((1f - download.progress.coerceIn(0f, 1f)) * 1_000_000).toLong()
            val previous = progress[key]
            val isActive = download.status in setOf(DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED)
            val observed = when {
                !isActive -> QueueProgressState(remaining, now)
                previous == null || previous.remainingBytes != remaining -> QueueProgressState(remaining, now)
                else -> previous
            }
            progress[key] = observed
            val stallMinutes = (now - observed.observedAtMillis) / 60_000L
            val threshold = preferences.rule(AlertType.DOWNLOAD_STALLED).threshold
            if (isActive && remaining > 0 && stallMinutes >= threshold) {
                issues += OperationsIssue(
                    id = "sab-stalled-${download.id}",
                    type = AlertType.DOWNLOAD_STALLED,
                    severity = preferences.rule(AlertType.DOWNLOAD_STALLED).severity,
                    title = "SABnzbd download appears stalled",
                    message = "${download.name} has not progressed for ${stallMinutes} minutes.",
                    service = "SABnzbd",
                    detectedAtMillis = now,
                    value = stallMinutes.toInt(),
                    actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open downloads", route = "downloads"))
                )
            }
        }

        failedHistory.filter { item ->
            item.status.contains("fail", ignoreCase = true) &&
                (item.completedTimestamp <= 0L || now - item.completedTimestamp * 1_000L <= FAILURE_HISTORY_WINDOW_MILLIS)
        }
            .take(5)
            .forEach { item ->
                issues += OperationsIssue(
                    id = "sab-history-failed-${item.id}",
                    type = AlertType.DOWNLOAD_FAILURE,
                    severity = preferences.rule(AlertType.DOWNLOAD_FAILURE).severity,
                    title = "Recent SABnzbd failure",
                    message = item.failMessage?.takeIf(String::isNotBlank) ?: item.name,
                    service = "SABnzbd",
                    detectedAtMillis = item.completedTimestamp.takeIf { it > 0 }?.times(1_000) ?: now,
                    actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open history", route = "downloads"))
                )
            }

        progress.keys.filter { it.startsWith("sabnzbd:") && it !in activeKeys }.forEach(progress::remove)
        return QueueAnalysis(issues.distinctBy { it.id }, progress)
    }

    fun analyzeHealth(
        service: String,
        warnings: List<ArrHealthWarning>,
        preferences: OperationsPreferences,
        now: Long
    ): List<OperationsIssue> = warnings.mapIndexed { index, warning ->
        val isUnavailable = warning.message.contains("unavailable", true) ||
            warning.message.contains("cannot connect", true) ||
            warning.message.contains("no indexers", true) ||
            warning.message.contains("no download client", true)
        val type = if (isUnavailable) AlertType.SERVICE_UNAVAILABLE else AlertType.ARR_HEALTH
        OperationsIssue(
            id = "health-${service.lowercase()}-${warning.source.hashCode()}-${warning.message.hashCode()}-$index",
            type = type,
            severity = preferences.rule(type).severity,
            title = "$service health warning",
            message = warning.message,
            service = service,
            detectedAtMillis = now,
            actions = listOf(
                OperationAction(OperationActionType.RETRY, "Retest services", service = service),
                OperationAction(OperationActionType.OPEN_DETAIL, "Manage", route = "settings/arr-management")
            )
        )
    }

    fun analyzeUpdate(
        update: ArrUpdateStatus,
        preferences: OperationsPreferences,
        now: Long
    ): OperationsIssue? = update.takeIf(ArrUpdateStatus::hasUpdate)?.let {
        OperationsIssue(
            id = "update-${it.service.lowercase()}-${it.availableVersion}",
            type = AlertType.SERVICE_UPDATE,
            severity = preferences.rule(AlertType.SERVICE_UPDATE).severity,
            title = "${it.service} update available",
            message = "${it.currentVersion.ifBlank { "Current version" }} -> ${it.availableVersion}",
            service = it.service,
            detectedAtMillis = now,
            actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open management", route = "settings/arr-management"))
        )
    }

    fun analyzeServer(
        status: ServerStatus,
        preferences: OperationsPreferences,
        now: Long
    ): List<OperationsIssue> = buildList {
        val array = status.array
        if (array != null) {
            val freePercent = (100 - array.usedPercent).coerceIn(0, 100)
            val lowDiskThreshold = preferences.rule(AlertType.LOW_DISK_SPACE).threshold
            if (freePercent <= lowDiskThreshold) {
                add(
                    OperationsIssue(
                        id = "unraid-low-disk",
                        type = AlertType.LOW_DISK_SPACE,
                        severity = preferences.rule(AlertType.LOW_DISK_SPACE).severity,
                        title = "Unraid storage is running low",
                        message = "$freePercent% free across the array.",
                        service = "Unraid",
                        detectedAtMillis = now,
                        value = freePercent,
                        actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open server", route = "server"))
                    )
                )
            }

            val hotThreshold = preferences.rule(AlertType.HIGH_DISK_TEMPERATURE).threshold
            array.disks.filter { it.temperature >= hotThreshold }.forEach { disk ->
                add(
                    OperationsIssue(
                        id = "unraid-hot-disk-${disk.name}",
                        type = AlertType.HIGH_DISK_TEMPERATURE,
                        severity = preferences.rule(AlertType.HIGH_DISK_TEMPERATURE).severity,
                        title = "${disk.name} is hot",
                        message = "${disk.temperature} C; alert threshold is $hotThreshold C.",
                        service = "Unraid",
                        detectedAtMillis = now,
                        value = disk.temperature,
                        actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open server", route = "server"))
                    )
                )
            }

            if (!array.isParityValid || array.state.name != "STARTED") {
                add(
                    OperationsIssue(
                        id = "unraid-parity-array",
                        type = AlertType.PARITY_WARNING,
                        severity = preferences.rule(AlertType.PARITY_WARNING).severity,
                        title = "Array or parity needs attention",
                        message = "Array: ${array.state.name.lowercase()}, parity: ${array.parityStatus}.",
                        service = "Unraid",
                        detectedAtMillis = now,
                        actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open server", route = "server"))
                    )
                )
            }
        }

        status.containers.filter { it.autoStart && it.state != ContainerState.RUNNING }.forEach { container ->
            add(
                OperationsIssue(
                    id = "unraid-container-${container.id}",
                    type = AlertType.CONTAINER_WARNING,
                    severity = preferences.rule(AlertType.CONTAINER_WARNING).severity,
                    title = "${container.name} is not running",
                    message = container.status.ifBlank { container.state.name.lowercase() },
                    service = "Unraid",
                    detectedAtMillis = now,
                    actions = listOf(
                        OperationAction(
                            type = OperationActionType.RESTART,
                            label = "Restart",
                            service = "Unraid",
                            containerId = container.id
                        ),
                        OperationAction(OperationActionType.OPEN_DETAIL, "Open server", route = "server")
                    )
                )
            )
        }
    }

    fun countIssue(
        type: AlertType,
        count: Int,
        title: String,
        message: String,
        service: String,
        route: String,
        preferences: OperationsPreferences,
        now: Long
    ): OperationsIssue? {
        if (count < preferences.rule(type).threshold) return null
        return OperationsIssue(
            id = "count-${type.name.lowercase()}",
            type = type,
            severity = preferences.rule(type).severity,
            title = title,
            message = message,
            service = service,
            detectedAtMillis = now,
            value = count,
            actions = listOf(OperationAction(OperationActionType.OPEN_DETAIL, "Open details", route = route))
        )
    }

    fun automationFailures(
        entries: List<AutomationAuditEntry>,
        preferences: OperationsPreferences,
        now: Long
    ): List<OperationsIssue> = entries.asSequence()
        .filterNot(AutomationAuditEntry::success)
        .filter { now - it.timestampMillis <= AUTOMATION_FAILURE_WINDOW_MILLIS }
        .take(5)
        .map { entry ->
            OperationsIssue(
                id = "automation-failure-${entry.id}",
                type = AlertType.AUTOMATION_FAILURE,
                severity = preferences.rule(AlertType.AUTOMATION_FAILURE).severity,
                title = "${entry.actionName} failed",
                message = entry.message,
                service = entry.source.name.lowercase().replaceFirstChar(Char::uppercase),
                detectedAtMillis = entry.timestampMillis
            )
        }
        .toList()

    private val FAILURE_WORDS = listOf("fail", "error", "warning", "blocked", "importblocked")
    private const val AUTOMATION_FAILURE_WINDOW_MILLIS = 24 * 60 * 60 * 1_000L
    private const val FAILURE_HISTORY_WINDOW_MILLIS = 7 * 24 * 60 * 60 * 1_000L
}
