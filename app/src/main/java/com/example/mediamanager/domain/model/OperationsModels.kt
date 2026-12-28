package com.example.mediamanager.domain.model

enum class OperationSeverity(val label: String) {
    INFO("Info"),
    WARNING("Warning"),
    CRITICAL("Critical")
}

enum class AlertChannel(
    val label: String,
    val channelId: String
) {
    ACTIVITY("Activity", "operations_activity"),
    WARNINGS("Warnings", "operations_warnings"),
    CRITICAL("Critical", "operations_critical")
}

enum class AlertType(
    val label: String,
    val description: String,
    val thresholdLabel: String? = null
) {
    DOWNLOAD_FAILURE(
        "Failed downloads and imports",
        "Failed SABnzbd jobs and blocked Radarr or Sonarr imports"
    ),
    DOWNLOAD_STALLED(
        "Stalled downloads",
        "Queue items that stop progressing",
        "Minutes without progress"
    ),
    DOWNLOAD_COMPLETE(
        "Queue completed",
        "The SABnzbd queue changes from active to empty"
    ),
    ARR_HEALTH(
        "Radarr and Sonarr health",
        "Health warnings reported by either service"
    ),
    SERVICE_UNAVAILABLE(
        "Unavailable services",
        "Configured services, indexers, or download clients become unavailable"
    ),
    WANTED_MEDIA(
        "Missing media",
        "Missing movie and episode count reaches the threshold",
        "Missing items"
    ),
    CUTOFF_UNMET(
        "Cutoff unmet",
        "Movie and episode cutoff-unmet count reaches the threshold",
        "Cutoff-unmet items"
    ),
    SUBTITLE_PROBLEM(
        "Subtitle problems",
        "Bazarr wanted subtitle count reaches the threshold",
        "Missing subtitles"
    ),
    LOW_DISK_SPACE(
        "Low disk space",
        "Unraid array free space falls below the threshold",
        "Free space percent"
    ),
    HIGH_DISK_TEMPERATURE(
        "High disk temperature",
        "An Unraid disk reaches the temperature threshold",
        "Temperature in C"
    ),
    PARITY_WARNING(
        "Array and parity",
        "The array stops or parity reports a problem"
    ),
    CONTAINER_WARNING(
        "Container warnings",
        "An auto-start Docker container is not running"
    ),
    AUTOMATION_FAILURE(
        "Automation failures",
        "Tasker or internal automation actions fail"
    ),
    SERVICE_UPDATE(
        "Service upgrades",
        "A Radarr or Sonarr upgrade is available"
    ),
    SERVER_STATE(
        "Server connectivity",
        "Unraid goes offline or recovers"
    )
}

data class AlertRule(
    val type: AlertType,
    val enabled: Boolean,
    val severity: OperationSeverity,
    val threshold: Int,
    val channel: AlertChannel
)

data class OperationsPreferences(
    val rules: Map<AlertType, AlertRule> = defaultRules(),
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: Int = 22,
    val quietHoursEnd: Int = 7,
    val allowCriticalDuringQuietHours: Boolean = true
) {
    fun rule(type: AlertType): AlertRule = rules[type] ?: defaultRule(type)

    companion object {
        fun defaultRules(): Map<AlertType, AlertRule> = AlertType.entries.associateWith(::defaultRule)

        fun defaultRule(type: AlertType): AlertRule = when (type) {
            AlertType.DOWNLOAD_FAILURE -> AlertRule(type, true, OperationSeverity.CRITICAL, 1, AlertChannel.CRITICAL)
            AlertType.DOWNLOAD_STALLED -> AlertRule(type, true, OperationSeverity.WARNING, 60, AlertChannel.WARNINGS)
            AlertType.DOWNLOAD_COMPLETE -> AlertRule(type, true, OperationSeverity.INFO, 1, AlertChannel.ACTIVITY)
            AlertType.ARR_HEALTH -> AlertRule(type, true, OperationSeverity.WARNING, 1, AlertChannel.WARNINGS)
            AlertType.SERVICE_UNAVAILABLE -> AlertRule(type, true, OperationSeverity.CRITICAL, 1, AlertChannel.CRITICAL)
            AlertType.WANTED_MEDIA -> AlertRule(type, true, OperationSeverity.INFO, 10, AlertChannel.ACTIVITY)
            AlertType.CUTOFF_UNMET -> AlertRule(type, true, OperationSeverity.INFO, 10, AlertChannel.ACTIVITY)
            AlertType.SUBTITLE_PROBLEM -> AlertRule(type, true, OperationSeverity.WARNING, 5, AlertChannel.WARNINGS)
            AlertType.LOW_DISK_SPACE -> AlertRule(type, true, OperationSeverity.CRITICAL, 10, AlertChannel.CRITICAL)
            AlertType.HIGH_DISK_TEMPERATURE -> AlertRule(type, true, OperationSeverity.WARNING, 50, AlertChannel.WARNINGS)
            AlertType.PARITY_WARNING -> AlertRule(type, true, OperationSeverity.CRITICAL, 1, AlertChannel.CRITICAL)
            AlertType.CONTAINER_WARNING -> AlertRule(type, true, OperationSeverity.WARNING, 1, AlertChannel.WARNINGS)
            AlertType.AUTOMATION_FAILURE -> AlertRule(type, true, OperationSeverity.WARNING, 1, AlertChannel.WARNINGS)
            AlertType.SERVICE_UPDATE -> AlertRule(type, true, OperationSeverity.INFO, 1, AlertChannel.ACTIVITY)
            AlertType.SERVER_STATE -> AlertRule(type, true, OperationSeverity.CRITICAL, 1, AlertChannel.CRITICAL)
        }
    }
}

enum class OperationActionType {
    RETRY,
    SEARCH,
    BLOCKLIST,
    RESTART,
    OPEN_DETAIL
}

data class OperationAction(
    val type: OperationActionType,
    val label: String,
    val service: String = "",
    val queueId: Int? = null,
    val mediaId: Int? = null,
    val containerId: String? = null,
    val route: String? = null
)

data class OperationsIssue(
    val id: String,
    val type: AlertType,
    val severity: OperationSeverity,
    val title: String,
    val message: String,
    val service: String,
    val detectedAtMillis: Long,
    val value: Int? = null,
    val actions: List<OperationAction> = emptyList()
)

data class OperationsSnapshot(
    val issues: List<OperationsIssue> = emptyList(),
    val sabQueueCount: Int = 0,
    val sabQueueAvailable: Boolean = false,
    val wantedCountsAvailable: Boolean = false,
    val subtitleCountAvailable: Boolean = false,
    val missingCount: Int = 0,
    val cutoffUnmetCount: Int = 0,
    val subtitleProblemCount: Int = 0,
    val serverOnline: Boolean? = null,
    val lastUpdatedMillis: Long = 0L
)

enum class OperationsHistoryKind {
    DETECTED,
    RESOLVED,
    ACTION,
    NOTIFICATION
}

data class OperationsHistoryEntry(
    val id: String,
    val timestampMillis: Long,
    val kind: OperationsHistoryKind,
    val severity: OperationSeverity,
    val title: String,
    val message: String,
    val service: String,
    val issueId: String? = null,
    val success: Boolean? = null
)

data class QueueProgressState(
    val remainingBytes: Long,
    val observedAtMillis: Long
)

data class AlertRuntimeState(
    val previousSabQueueCount: Int = -1,
    val previousWantedCount: Int = -1,
    val previousSubtitleCount: Int = -1,
    val previousServerOnline: Boolean? = null,
    val activeIssueIds: Set<String> = emptySet(),
    val activeIssueTitles: Map<String, String> = emptyMap(),
    val lastNotifiedFingerprints: Map<String, String> = emptyMap(),
    val queueProgress: Map<String, QueueProgressState> = emptyMap()
)

data class ArrHealthWarning(
    val source: String,
    val type: String,
    val message: String
)

data class ArrUpdateStatus(
    val service: String,
    val currentVersion: String,
    val availableVersion: String?
) {
    val hasUpdate: Boolean
        get() = !availableVersion.isNullOrBlank() && availableVersion != currentVersion
}
