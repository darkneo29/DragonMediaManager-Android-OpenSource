package com.example.mediamanager.ui.screens.radarr

import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.domain.library.isComingSoon
import com.example.mediamanager.domain.library.qualityBadge
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.ui.components.PosterStatus

enum class MovieLibraryFilter(val label: String) {
    ALL("All"),
    AVAILABLE("Available"),
    MISSING("Missing"),
    UNMONITORED("Unmonitored");

    fun includes(movie: Movie): Boolean = when (this) {
        ALL -> true
        AVAILABLE -> movie.hasFile
        MISSING -> movie.monitored && !movie.hasFile
        UNMONITORED -> !movie.monitored
    }
}

enum class MovieLibrarySort(val label: String) {
    TITLE("Title"),
    DATE_ADDED("Date Added"),
    YEAR("Year"),
    SIZE("Size")
}

data class RadarrUiState(
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val isFiltering: Boolean = false,
    val isBulkUpdating: Boolean = false,
    val actionMessage: String? = null,
    val movies: List<Movie> = emptyList(),
    val filteredMovies: List<Movie> = emptyList(),
    val error: String? = null,
    val searchQuery: String = "",
    val filter: MovieLibraryFilter = MovieLibraryFilter.ALL,
    val sort: MovieLibrarySort = MovieLibrarySort.TITLE,
    val layout: LibraryLayout = LibraryLayout.GRID,
    val isConfigured: Boolean = false,
    /** Set of Radarr movie IDs that have missing subtitles in Bazarr. */
    val moviesWithMissingSubtitles: Set<Int> = emptySet(),
    val isBazarrConfigured: Boolean = false,
    /** Radarr queue progress (0-100) keyed by movie ID. */
    val downloadProgress: Map<Int, Float> = emptyMap(),
    val selectionMode: Boolean = false,
    val selectedIds: Set<Int> = emptySet(),
    val qualityProfiles: List<QualityProfile> = emptyList()
)

/** Poster/list status for a movie including live download progress. */
fun Movie.posterStatus(downloadPercent: Float?): PosterStatus = PosterStatus.forMovie(
    hasFile = hasFile,
    monitored = monitored,
    isUpcoming = isComingSoon,
    downloadPercent = downloadPercent,
    qualityLabel = qualityBadge()
)

/** Search, filter, then sort in a single pass (ties keep title order). */
fun filterAndSortMovies(
    movies: List<Movie>,
    query: String,
    filter: MovieLibraryFilter,
    sort: MovieLibrarySort
): List<Movie> {
    val comparator: Comparator<Movie> = when (sort) {
        MovieLibrarySort.TITLE -> compareBy { it.title.lowercase() }
        MovieLibrarySort.DATE_ADDED -> compareByDescending<Movie> { it.added.orEmpty() }
            .thenBy { it.title.lowercase() }
        MovieLibrarySort.YEAR -> compareByDescending<Movie> { it.year }
            .thenBy { it.title.lowercase() }
        MovieLibrarySort.SIZE -> compareByDescending<Movie> { it.sizeOnDisk }
            .thenBy { it.title.lowercase() }
    }
    return movies.asSequence()
        .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) || it.originalTitle.contains(query, ignoreCase = true) }
        .filter(filter::includes)
        .sortedWith(comparator)
        .toList()
}
