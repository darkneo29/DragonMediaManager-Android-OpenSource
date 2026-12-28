package com.example.mediamanager.wear.data.dashboard

import java.time.LocalDate

/** Mirrors the iOS watch dashboard snapshot, built on-watch directly from each server. */
data class WearDashboardSnapshot(
    val generatedAtMillis: Long? = null,
    val movieCount: Int? = null,
    val showCount: Int? = null,
    val subtitleMissingCount: Int? = null,
    val services: List<WearServiceSummary> = emptyList(),
    val downloads: WearDownloadsSummary = WearDownloadsSummary.NotConfigured,
    val upcoming: List<WearUpcomingItem> = emptyList(),
    val upcomingError: String? = null
)

enum class WearServiceState { READY, WARNING, NOT_CONFIGURED }

data class WearServiceSummary(
    val id: String,
    val name: String,
    val state: WearServiceState,
    val detail: String
)

data class WearDownloadsSummary(
    val isConfigured: Boolean,
    val isPaused: Boolean = false,
    val speedBytesPerSecond: Long = 0,
    val activeCount: Int = 0,
    val queuedCount: Int = 0,
    val items: List<WearDownloadItem> = emptyList(),
    val errorMessage: String? = null
) {
    val statusText: String
        get() = when {
            !isConfigured -> "Not configured"
            errorMessage != null -> errorMessage
            isPaused -> "Paused"
            activeCount > 0 -> "$activeCount active"
            queuedCount > 0 -> "$queuedCount queued"
            else -> "Idle"
        }

    companion object {
        val NotConfigured = WearDownloadsSummary(isConfigured = false)
    }
}

data class WearDownloadItem(
    val id: String,
    val name: String,
    val status: String,
    val progress: Double,
    val timeLeft: String
) {
    /** Progress clamped to 0..1, tolerant of NaN/infinite inputs. */
    val progressFraction: Float
        get() = if (progress.isFinite()) (progress / 100.0).coerceIn(0.0, 1.0).toFloat() else 0f

    val progressPercent: Int get() = (progressFraction * 100).toInt()
}

enum class WearUpcomingKind(val label: String) { MOVIE("Movie"), EPISODE("Episode") }

data class WearUpcomingItem(
    val id: String,
    val title: String,
    val date: LocalDate,
    val kind: WearUpcomingKind,
    val detail: String
)
