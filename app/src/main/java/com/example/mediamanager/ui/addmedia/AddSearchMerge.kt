package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow

/** Debounce applied to add-screen lookups (iOS 300ms). */
const val ADD_SEARCH_DEBOUNCE_MS = 300L

/** Debounce applied to the Discover search bar (iOS 350ms). */
const val DISCOVER_SEARCH_DEBOUNCE_MS = 350L

private val NON_ALNUM_REGEX = Regex("[^a-z0-9 ]")

/** Lower-cased title with punctuation and articles collapsed, for fuzzy title+year matching. */
fun normalizedTitle(title: String): String =
    title.lowercase()
        .replace("&", "and")
        .replace(NON_ALNUM_REGEX, " ")
        .split(' ')
        .filter { it.isNotBlank() && it != "the" && it != "a" && it != "an" }
        .joinToString(" ")

fun titleYearKey(title: String, year: Int?): String = "${normalizedTitle(title)}|${year ?: 0}"

/** TMDB matches not already returned by Radarr (dedupe by TMDB id) — shown under "More Results". */
fun tmdbOnlyMovies(radarrResults: List<Movie>, tmdbResults: List<TmdbMovie>): List<TmdbMovie> {
    val radarrIds = radarrResults.map { it.tmdbId }.toSet()
    return tmdbResults.filter { it.id !in radarrIds }.distinctBy { it.id }
}

/**
 * TMDB TV matches not already returned by Sonarr. TMDB search results do not carry TVDB ids, so
 * duplicates are detected by TVDB id when known, otherwise by normalised title + year.
 */
fun tmdbOnlySeries(sonarrResults: List<Series>, tmdbResults: List<TmdbTVShow>): List<TmdbTVShow> {
    val tvdbIds = sonarrResults.map { it.tvdbId }.toSet()
    val keys = sonarrResults.map { titleYearKey(it.title, it.year.takeIf { y -> y > 0 }) }.toSet()
    val titles = sonarrResults.map { normalizedTitle(it.title) }.toSet()
    return tmdbResults.filter { show ->
        val tvdb = show.tvdbId
        when {
            tvdb != null && tvdb in tvdbIds -> false
            show.year == null -> normalizedTitle(show.name) !in titles
            else -> titleYearKey(show.name, show.year) !in keys
        }
    }.distinctBy { it.id }
}

/** Library lookup used by Discover to decide between "open detail" and "Quick Add". */
data class LibraryIndex(
    val moviesByTmdbId: Map<Int, Int> = emptyMap(),
    val seriesByTvdbId: Map<Int, Int> = emptyMap(),
    val seriesByTitleYear: Map<String, Int> = emptyMap()
) {
    fun movieLibraryId(tmdbId: Int): Int? = moviesByTmdbId[tmdbId]

    fun seriesLibraryId(tvdbId: Int?, name: String, year: Int?): Int? =
        tvdbId?.let { seriesByTvdbId[it] } ?: seriesByTitleYear[titleYearKey(name, year)]

    fun withMovie(tmdbId: Int, libraryId: Int) = copy(moviesByTmdbId = moviesByTmdbId + (tmdbId to libraryId))

    fun withSeries(tvdbId: Int?, name: String, year: Int?, libraryId: Int) = copy(
        seriesByTvdbId = if (tvdbId != null) seriesByTvdbId + (tvdbId to libraryId) else seriesByTvdbId,
        seriesByTitleYear = seriesByTitleYear + (titleYearKey(name, year) to libraryId)
    )

    companion object {
        fun from(movies: List<Movie>, series: List<Series>) = LibraryIndex(
            moviesByTmdbId = movies.associate { it.tmdbId to it.id },
            seriesByTvdbId = series.associate { it.tvdbId to it.id },
            seriesByTitleYear = series.associate { titleYearKey(it.title, it.year.takeIf { y -> y > 0 }) to it.id }
        )
    }
}
