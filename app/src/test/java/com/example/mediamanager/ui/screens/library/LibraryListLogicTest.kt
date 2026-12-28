package com.example.mediamanager.ui.screens.library

import com.example.mediamanager.domain.library.LibraryAssistant
import com.example.mediamanager.domain.library.SeriesDownloadActivity
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.Season
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.components.PosterStatus
import com.example.mediamanager.ui.screens.radarr.MovieLibraryFilter
import com.example.mediamanager.ui.screens.radarr.MovieLibrarySort
import com.example.mediamanager.ui.screens.radarr.filterAndSortMovies
import com.example.mediamanager.ui.screens.radarr.posterStatus
import com.example.mediamanager.ui.screens.sonarr.SeriesLibraryFilter
import com.example.mediamanager.ui.screens.sonarr.SeriesLibrarySort
import com.example.mediamanager.ui.screens.sonarr.filterAndSortSeries
import com.example.mediamanager.ui.screens.sonarr.posterStatus
import com.example.mediamanager.ui.screens.sonarr.posterSubtitle
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryListLogicTest {

    private fun movie(id: Int, title: String, hasFile: Boolean = false, monitored: Boolean = true, year: Int = 2000,
                      added: String? = null, size: Long = 0, status: String = "released") = Movie(
        id = id, title = title, originalTitle = title, status = status, overview = "", year = year, posterUrl = null,
        fanartUrl = null, hasFile = hasFile, monitored = monitored, path = "", qualityProfileId = 1, tmdbId = id,
        imdbId = null, runtime = 0, sizeOnDisk = size, studio = "", genres = emptyList(), digitalRelease = null,
        physicalRelease = null, inCinemas = null, added = added
    )

    private fun series(id: Int, title: String, status: String = "continuing", files: Int = 0, total: Int = 10,
                       monitored: Boolean = true, added: String? = null) = Series(
        id = id, title = title, status = status, overview = "", network = "", year = 2010, posterUrl = null,
        bannerUrl = null, seasons = listOf(Season(0, true, 1, 0, 0.0), Season(1, true, 5, 0, 0.0), Season(2, true, 5, 0, 0.0)),
        monitored = monitored, path = "", qualityProfileId = 1, tvdbId = id, episodeCount = total,
        episodeFileCount = files, sizeOnDisk = 0, nextAiring = null, firstAired = null, added = added
    )

    @Test fun assistantCombinesBothLibrariesAndRanksTitlesAbovePlots() = runTest {
        val movies = listOf(
            movie(1, "Space", hasFile = true, size = 10).copy(genres = listOf("Adventure")),
            movie(2, "Étoile", size = 30).copy(overview = "A crew exploring space"),
            movie(3, "Third", monitored = false)
        )
        val shows = listOf(series(1, "Space Patrol", files = 3), series(2, "Studio", files = 10))
        suspend fun titles(q: String) = LibraryAssistant.search(q, movies, shows).hits.map { it.title }
        assertEquals(listOf("Space", "Space Patrol", "Étoile"), titles("space"))
        assertEquals(listOf("Étoile"), titles("etoile"))
        assertEquals(listOf("Space"), titles("available adventure movies"))
        assertEquals(listOf("Étoile"), titles("How many missing movies do I have?"))
        assertEquals(listOf("Studio"), titles("complete TV shows"))
        assertEquals(listOf("Space Patrol"), titles("missing episodes"))
        assertEquals(listOf("Third"), titles("unmonitored"))
        assertEquals("Étoile", titles("largest").first())
        assertEquals(40L, LibraryAssistant.search("", movies, shows).totalBytes)
        assertEquals(2, titles("TV shows from 2010").size)
    }

    @Test fun assistantBoundsRowsWithoutLosingTotals() = runTest {
        val result = LibraryAssistant.search("", (1..405).map { movie(it, "Film $it", size = 12) }, emptyList())
        assertEquals(200, result.hits.size)
        assertEquals(405, result.movieCount)
        assertEquals(4860L, result.totalBytes)
    }

    @Test fun posterPrefersMatchingTitleOverTaglineAndFallsBackToLargestLine() {
        val lines = listOf("THIS SUMMER" to 80, "SPACE" to 40, "PATROL" to 30)
        assertEquals("Space Patrol", LibraryAssistant.posterQuery(lines, sequenceOf("Space", "Space Patrol")))
        assertEquals("THIS SUMMER", LibraryAssistant.posterQuery(lines, emptySequence()))
        assertNull(LibraryAssistant.posterQuery(listOf("..." to 30), emptySequence()))
    }

    @Test fun movieFiltersAndSorts() {
        val movies = listOf(
            movie(1, "beta", hasFile = true, year = 1999, added = "2024-01-01T00:00:00Z", size = 5),
            movie(2, "Alpha", hasFile = false, year = 2010, added = "2025-01-01T00:00:00Z", size = 1),
            movie(3, "Gamma", monitored = false, year = 2005, size = 9)
        )
        assertEquals(listOf(2, 1, 3), filterAndSortMovies(movies, "", MovieLibraryFilter.ALL, MovieLibrarySort.TITLE).map { it.id })
        assertEquals(listOf(2, 1, 3), filterAndSortMovies(movies, "", MovieLibraryFilter.ALL, MovieLibrarySort.DATE_ADDED).map { it.id })
        assertEquals(listOf(2, 3, 1), filterAndSortMovies(movies, "", MovieLibraryFilter.ALL, MovieLibrarySort.YEAR).map { it.id })
        assertEquals(listOf(3, 1, 2), filterAndSortMovies(movies, "", MovieLibraryFilter.ALL, MovieLibrarySort.SIZE).map { it.id })
        assertEquals(listOf(1), filterAndSortMovies(movies, "", MovieLibraryFilter.AVAILABLE, MovieLibrarySort.TITLE).map { it.id })
        assertEquals(listOf(2), filterAndSortMovies(movies, "", MovieLibraryFilter.MISSING, MovieLibrarySort.TITLE).map { it.id })
        assertEquals(listOf(3), filterAndSortMovies(movies, "", MovieLibraryFilter.UNMONITORED, MovieLibrarySort.TITLE).map { it.id })
        assertEquals(listOf(3), filterAndSortMovies(movies, "gam", MovieLibraryFilter.ALL, MovieLibrarySort.TITLE).map { it.id })
    }

    @Test fun seriesStatusFilters() {
        val shows = listOf(
            series(1, "A", status = "continuing", files = 10),
            series(2, "B", status = "ended", files = 3),
            series(3, "C", status = "upcoming", total = 0),
            series(4, "D", monitored = false)
        )
        fun ids(filter: SeriesLibraryFilter) = filterAndSortSeries(shows, "", filter, SeriesLibrarySort.TITLE).map { it.id }
        assertEquals(listOf(1, 4), ids(SeriesLibraryFilter.CONTINUING))
        assertEquals(listOf(2), ids(SeriesLibraryFilter.ENDED))
        assertEquals(listOf(3), ids(SeriesLibraryFilter.UPCOMING))
        assertEquals(listOf(1), ids(SeriesLibraryFilter.COMPLETE))
        assertEquals(listOf(2), ids(SeriesLibraryFilter.MISSING))
        assertEquals(listOf(4), ids(SeriesLibraryFilter.UNMONITORED))
        assertEquals(listOf(1, 2, 3, 4), filterAndSortSeries(shows, "", SeriesLibraryFilter.ALL, SeriesLibrarySort.PROGRESS).map { it.id })
    }

    @Test fun posterStatusesIncludeDownloads() {
        assertEquals(PosterStatus.Downloading(40f), movie(1, "a").posterStatus(40f))
        assertEquals(PosterStatus.Missing, movie(1, "a").posterStatus(null))
        assertEquals(PosterStatus.Upcoming, movie(1, "a", status = "announced").posterStatus(null))
        assertEquals(PosterStatus.Unmonitored, movie(1, "a", monitored = false).posterStatus(null))
        assertEquals(PosterStatus.Downloading(50f, 3), series(1, "a").posterStatus(SeriesDownloadActivity(3, 50f)))
        assertEquals(PosterStatus.Partial(2, 10), series(1, "a", files = 2).posterStatus(null))
        assertEquals("2010 · 2 seasons", series(1, "a").posterSubtitle())
    }

    private fun release(guid: String, rejected: Boolean, indexerId: Int = 1, rejections: List<String> = emptyList()) = MovieRelease(
        guid = guid, quality = "1080p", title = "T $guid", size = 1, age = 0, indexer = "i", indexerId = indexerId,
        seeders = null, leechers = null, protocol = "usenet", rejected = rejected, rejections = rejections,
        customFormatScore = 0, releaseGroup = ""
    )

    @Test fun releaseRules() {
        val ordered = ReleaseRules.order(listOf(release("r1", true), release("a1", false), release("r2", true), release("a2", false)))
        assertEquals(listOf("a1", "a2", "r1", "r2"), ordered.map { it.guid })
        assertTrue(ReleaseRules.canGrab(release("x", true)))
        assertFalse(ReleaseRules.canGrab(release("", false)))
        assertFalse(ReleaseRules.canGrab(release("x", false, indexerId = 0)))
        val rejected = release("x", true, rejections = listOf("Quality already met", "Too old"))
        assertEquals("Download Despite Rejections", ReleaseRules.confirmButtonLabel(rejected))
        assertTrue(ReleaseRules.confirmationMessage(rejected).contains("Quality already met; Too old"))
        assertTrue(ReleaseRules.confirmationMessage(release("y", true)).contains("The release was not approved."))
    }

    @Test fun releaseControllerKeepsResultsWhenGrabFails() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val controller = ReleaseSearchController(scope)
        var grabbed = false
        val grabResult = CompletableDeferred<Resource<Unit>>()
        controller.open(
            title = "Movie",
            load = { Resource.Success(listOf(release("r", true), release("a", false))) },
            grab = { grabResult.await() },
            onGrabbed = { grabbed = true }
        )
        assertEquals(listOf("a", "r"), controller.state.value!!.releases.map { it.guid })
        controller.grab(release("a", false))
        assertEquals("a", controller.state.value!!.grabbingGuid)
        controller.dismiss() // ignored while grabbing
        grabResult.complete(Resource.Error("refused"))
        assertNull(controller.state.value!!.grabbingGuid)
        assertTrue(controller.state.value!!.grabError!!.contains("refused"))
        assertEquals(2, controller.state.value!!.releases.size)

        controller.open("Movie", load = { Resource.Success(listOf(release("a", false))) }, grab = { Resource.Success(Unit) }, onGrabbed = { grabbed = true })
        controller.grab(release("a", false))
        assertNull(controller.state.value)
        assertTrue(grabbed)
    }
}
