package com.example.mediamanager.ui.screens.sonarr

import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.domain.library.SeriesDownloadActivity
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.components.PosterStatus

enum class SeriesLibraryFilter(val label: String) {
    ALL("All"),
    CONTINUING("Continuing"),
    ENDED("Ended"),
    UPCOMING("Upcoming"),
    MISSING("Missing"),
    COMPLETE("Complete"),
    UNMONITORED("Unmonitored");

    fun includes(series: Series): Boolean = when (this) {
        ALL -> true
        CONTINUING -> series.status.equals("continuing", ignoreCase = true)
        ENDED -> series.status.equals("ended", ignoreCase = true)
        UPCOMING -> series.status.equals("upcoming", ignoreCase = true)
        MISSING -> series.monitored && series.episodeFileCount < series.episodeCount
        COMPLETE -> series.episodeCount > 0 && series.episodeFileCount >= series.episodeCount
        UNMONITORED -> !series.monitored
    }
}

enum class SeriesLibrarySort(val label: String) {
    TITLE("Title"),
    DATE_ADDED("Date Added"),
    YEAR("Year"),
    SIZE("Size"),
    PROGRESS("Progress")
}

data class SonarrUiState(
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val isFiltering: Boolean = false,
    val isBulkUpdating: Boolean = false,
    val actionMessage: String? = null,
    val series: List<Series> = emptyList(),
    val filteredSeries: List<Series> = emptyList(),
    val error: String? = null,
    val searchQuery: String = "",
    val filter: SeriesLibraryFilter = SeriesLibraryFilter.ALL,
    val sort: SeriesLibrarySort = SeriesLibrarySort.TITLE,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val isConfigured: Boolean = false,
    /** Set of Sonarr series IDs that have episodes with missing subtitles in Bazarr. */
    val seriesWithMissingSubtitles: Set<Int> = emptySet(),
    val isBazarrConfigured: Boolean = false,
    /** Sonarr queue activity keyed by series ID. */
    val downloadActivity: Map<Int, SeriesDownloadActivity> = emptyMap(),
    val selectionMode: Boolean = false,
    val selectedIds: Set<Int> = emptySet(),
    val qualityProfiles: List<QualityProfile> = emptyList()
)

fun Series.posterStatus(activity: SeriesDownloadActivity?): PosterStatus = PosterStatus.forSeries(
    monitored = monitored,
    episodeFileCount = episodeFileCount,
    episodeCount = episodeCount,
    downloadPercent = activity?.progress,
    downloadingEpisodes = activity?.episodeCount ?: 1
)

/** "2019 · 3 seasons" poster subtitle ("TBA" when unknown). */
fun Series.posterSubtitle(): String {
    val seasonCount = seasons.count { it.seasonNumber > 0 }
    val parts = buildList {
        if (year > 0) add(year.toString())
        if (seasonCount > 0) add("$seasonCount season${if (seasonCount == 1) "" else "s"}")
    }
    return parts.joinToString(" · ").ifBlank { "TBA" }
}

/** Search, filter, then sort in a single pass (ties keep title order). */
fun filterAndSortSeries(
    series: List<Series>,
    query: String,
    filter: SeriesLibraryFilter,
    sort: SeriesLibrarySort
): List<Series> {
    val comparator: Comparator<Series> = when (sort) {
        SeriesLibrarySort.TITLE -> compareBy { it.title.lowercase() }
        SeriesLibrarySort.DATE_ADDED -> compareByDescending<Series> { it.added.orEmpty() }
            .thenBy { it.title.lowercase() }
        SeriesLibrarySort.YEAR -> compareByDescending<Series> { it.year }
            .thenBy { it.title.lowercase() }
        SeriesLibrarySort.SIZE -> compareByDescending<Series> { it.sizeOnDisk }
            .thenBy { it.title.lowercase() }
        SeriesLibrarySort.PROGRESS -> compareByDescending<Series> {
            if (it.episodeCount == 0) 0f else it.episodeFileCount.toFloat() / it.episodeCount
        }.thenBy { it.title.lowercase() }
    }
    return series.asSequence()
        .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.network.contains(query, ignoreCase = true) }
        .filter(filter::includes)
        .sortedWith(comparator)
        .toList()
}
