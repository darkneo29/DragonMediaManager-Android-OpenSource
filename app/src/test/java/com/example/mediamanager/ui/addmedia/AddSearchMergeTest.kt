package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

fun testMovie(tmdbId: Int, title: String = "Movie $tmdbId", id: Int = 0, year: Int = 2020) = Movie(
    id = id, title = title, originalTitle = title, status = "released", overview = "", year = year,
    posterUrl = null, fanartUrl = null, hasFile = false, monitored = true, path = "", qualityProfileId = 1,
    tmdbId = tmdbId, imdbId = null, runtime = 100, sizeOnDisk = 0, studio = "", genres = emptyList(),
    digitalRelease = null, physicalRelease = null, inCinemas = null
)

fun testSeries(tvdbId: Int, title: String, year: Int, id: Int = 0) = Series(
    id = id, title = title, status = "continuing", overview = "", network = "", year = year, posterUrl = null,
    bannerUrl = null, seasons = emptyList(), monitored = true, path = "", qualityProfileId = 1, tvdbId = tvdbId,
    episodeCount = 0, episodeFileCount = 0, sizeOnDisk = 0, nextAiring = null, firstAired = null
)

fun testTmdbMovie(id: Int, title: String = "Tmdb $id") =
    TmdbMovie(id, title, null, null, null, null, 2020, 7.0)

fun testTmdbShow(id: Int, name: String, year: Int?, tvdbId: Int? = null) =
    TmdbTVShow(id, name, null, null, null, null, year, 8.0, tvdbId = tvdbId)

class AddSearchMergeTest {
    @Test fun tmdbOnlyMoviesDropsRadarrMatches() {
        val merged = tmdbOnlyMovies(
            listOf(testMovie(1), testMovie(2)),
            listOf(testTmdbMovie(2), testTmdbMovie(3), testTmdbMovie(3))
        )
        assertEquals(listOf(3), merged.map { it.id })
    }

    @Test fun tmdbOnlySeriesDedupesByTvdbOrTitleYear() {
        val sonarr = listOf(testSeries(100, "The Office", 2005), testSeries(200, "Severance", 2022))
        val tmdb = listOf(
            testTmdbShow(1, "Office", 2005),           // title (article-insensitive) + year match
            testTmdbShow(2, "The Office", 2001),       // UK version: different year
            testTmdbShow(3, "Anything", 2022, tvdbId = 200),
            testTmdbShow(4, "Severance", null)         // no year: title match
        )
        assertEquals(listOf(2), tmdbOnlySeries(sonarr, tmdb).map { it.id })
    }

    @Test fun libraryIndexMatchesAndOptimisticUpdates() {
        val index = LibraryIndex.from(
            listOf(testMovie(tmdbId = 10, id = 5)),
            listOf(testSeries(tvdbId = 77, title = "Dark", year = 2017, id = 9))
        )
        assertEquals(5, index.movieLibraryId(10))
        assertNull(index.movieLibraryId(11))
        assertEquals(9, index.seriesLibraryId(77, "whatever", null))
        assertEquals(9, index.seriesLibraryId(null, "Dark", 2017))
        assertNull(index.seriesLibraryId(null, "Dark", 2018))

        val updated = index.withMovie(11, 6).withSeries(null, "Lost", 2004, 12)
        assertEquals(6, updated.movieLibraryId(11))
        assertEquals(12, updated.seriesLibraryId(null, "Lost", 2004))
    }
}
