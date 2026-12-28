package com.example.mediamanager.ui.screens.downloads

import com.example.mediamanager.domain.model.ArrActivityRecord
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.HistoryItem
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.WantedKind

/** Top-level Downloads segments (iOS segmented picker). */
enum class DownloadsSegment(val title: String) {
    ACTIVE("Active"),
    ACTIVITY("Activity"),
    WANTED("Wanted"),
    HISTORY("History")
}

/** Radarr/Sonarr activity sub-segments. */
enum class ActivitySection(val title: String) {
    QUEUE("Queue"),
    HISTORY("History"),
    BLOCKLIST("Blocklist")
}

data class DownloadsUiState(
    val serverGeneration: Long = 0,
    val isLoading: Boolean = false,
    val hasLoaded: Boolean = false,
    val arrQueueError: String? = null,
    val wantedError: String? = null,
    val historyError: String? = null,
    val downloads: List<Download> = emptyList(),
    val arrQueueItems: List<ArrQueueItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val wantedItems: List<WantedItem> = emptyList(),
    val subtitleWantedItems: List<BazarrWantedItem> = emptyList(),
    val subtitleWantedTotal: Int = 0,
    val subtitleError: String? = null,
    val error: String? = null,
    val actionMessage: String? = null,
    val isPaused: Boolean = false,
    val speed: String = "",
    val sizeLeft: String = "",
    val timeLeft: String = "",
    val isConfigured: Boolean = false,
    val isSonarrConfigured: Boolean = false,
    val isRadarrConfigured: Boolean = false,
    val isBazarrConfigured: Boolean = false,
    // iOS parity additions
    val segment: DownloadsSegment = DownloadsSegment.ACTIVE,
    val activitySection: ActivitySection = ActivitySection.QUEUE,
    val wantedKind: WantedKind = WantedKind.MISSING,
    /** True while the 5s queue poll is running (drives the "● Live" indicator). */
    val isLive: Boolean = false,
    val speedBytesPerSec: Long = 0L,
    val isUpdatingQueue: Boolean = false,
    val isLoadingQueue: Boolean = false,
    val isLoadingActivity: Boolean = false,
    val isLoadingWanted: Boolean = false,
    val isLoadingHistory: Boolean = false,
    val arrHistory: List<ArrActivityRecord> = emptyList(),
    val arrBlocklist: List<ArrActivityRecord> = emptyList(),
    val activityError: String? = null,
    val actionIsError: Boolean = false,
    /** [wantedKey]s whose search command is in flight (per-item spinner). */
    val searchingWantedKeys: Set<String> = emptySet()
) {
    val isArrConfigured: Boolean get() = isRadarrConfigured || isSonarrConfigured

    /** Count shown on the Activity segment ("Activity (3)"). */
    val activityCount: Int get() = arrQueueItems.size

    /** Count shown on the Wanted segment: missing media (iOS counts missing movies + episodes). */
    val wantedCount: Int get() = wantedItems.count { it.kind == WantedKind.MISSING }

    fun isRefreshing(segment: DownloadsSegment): Boolean = when (segment) {
        DownloadsSegment.ACTIVE -> isLoadingQueue
        DownloadsSegment.ACTIVITY -> isLoadingActivity
        DownloadsSegment.WANTED -> isLoadingWanted
        DownloadsSegment.HISTORY -> isLoadingHistory
    }

    fun canRefresh(segment: DownloadsSegment): Boolean = when (segment) {
        DownloadsSegment.ACTIVE, DownloadsSegment.HISTORY -> isConfigured
        DownloadsSegment.ACTIVITY -> isArrConfigured
        DownloadsSegment.WANTED -> isArrConfigured || isBazarrConfigured
    }
}

/** Stable key for a wanted row (movie and episode ids can collide). */
val WantedItem.wantedKey: String
    get() = "${if (this is WantedItem.Movie) "movie" else "episode"}_${id}_$kind"

private fun matchesTerm(term: String, vararg fields: String?): Boolean =
    fields.any { it?.contains(term, ignoreCase = true) == true }

internal fun filterDownloads(downloads: List<Download>, query: String): List<Download> {
    val term = query.trim()
    if (term.isEmpty()) return downloads
    return downloads.filter { matchesTerm(term, it.name, it.category, it.status.name) }
}

internal fun filterArrQueueItems(items: List<ArrQueueItem>, query: String): List<ArrQueueItem> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { item ->
        matchesTerm(term, item.title, item.service, item.status, item.trackedState, item.trackedStatus,
            item.statusDisplay, item.errorMessage) || item.statusMessages.any { it.contains(term, ignoreCase = true) }
    }
}

internal fun filterWantedItems(items: List<WantedItem>, query: String): List<WantedItem> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { matchesTerm(term, it.title) }
}

internal fun filterSubtitleWantedItems(items: List<BazarrWantedItem>, query: String): List<BazarrWantedItem> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { matchesTerm(term, it.title) }
}

internal fun filterHistoryItems(items: List<HistoryItem>, query: String): List<HistoryItem> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { matchesTerm(term, it.name, it.category, it.status, it.failMessage) }
}

internal fun filterArrHistory(items: List<ArrActivityRecord>, query: String): List<ArrActivityRecord> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { matchesTerm(term, it.displayTitle, it.eventLabel, it.service, it.message) }
}

internal fun filterArrBlocklist(items: List<ArrActivityRecord>, query: String): List<ArrActivityRecord> {
    val term = query.trim()
    if (term.isEmpty()) return items
    return items.filter { matchesTerm(term, it.displayTitle, it.service, it.message, it.indexer) }
}

/** Filters only presentation lists; status and actions continue to use the complete server state. */
internal fun DownloadsUiState.filteredBy(query: String): DownloadsUiState {
    val term = query.trim()
    if (term.isEmpty()) return this
    return copy(
        downloads = filterDownloads(downloads, term),
        arrQueueItems = filterArrQueueItems(arrQueueItems, term),
        wantedItems = filterWantedItems(wantedItems, term),
        subtitleWantedItems = filterSubtitleWantedItems(subtitleWantedItems, term),
        history = filterHistoryItems(history, term),
        arrHistory = filterArrHistory(arrHistory, term),
        arrBlocklist = filterArrBlocklist(arrBlocklist, term)
    )
}
