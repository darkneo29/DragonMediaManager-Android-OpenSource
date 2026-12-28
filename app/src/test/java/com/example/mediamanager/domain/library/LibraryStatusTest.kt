package com.example.mediamanager.domain.library

import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class LibraryStatusTest {

    private fun queue(id: Int, size: Long, left: Long, movieId: Int? = null, seriesId: Int? = null) = ArrQueueItem(
        id = id, service = "x", title = "t", status = "downloading", trackedStatus = "ok",
        size = size, sizeLeft = left, timeLeft = "", movieId = movieId, seriesId = seriesId
    )

    @Test fun movieProgressKeepsFurthestItemPerMovie() {
        val progress = movieDownloadProgress(listOf(queue(1, 100, 75, movieId = 5), queue(2, 100, 10, movieId = 5), queue(3, 100, 100)))
        assertEquals(mapOf(5 to 90f), progress)
    }

    @Test fun seriesActivityAveragesEpisodes() {
        val activity = seriesDownloadActivity(listOf(queue(1, 100, 50, seriesId = 7), queue(2, 100, 0, seriesId = 7)))
        assertEquals(SeriesDownloadActivity(episodeCount = 2, progress = 75f), activity[7])
    }

    @Test fun qualityBadgeFromResolution() {
        assertEquals("4K", movie(file(2160)).qualityBadge())
        assertEquals("1080p", movie(file(1080)).qualityBadge())
        assertEquals("480p", movie(file(480)).qualityBadge())
        assertEquals("DVD", movie(file(0, "DVD")).qualityBadge())
        assertNull(movie(null).qualityBadge())
    }

    @Test fun episodeAiredAndSummary() {
        val today = LocalDate.of(2026, 1, 10)
        val now = Instant.parse("2026-01-10T12:00:00Z")
        val episodes = listOf(
            episode(1, "2026-01-01", hasFile = true, monitored = true),
            episode(2, "2026-01-05", hasFile = false, monitored = true),
            episode(3, "2026-01-06", hasFile = false, monitored = false),
            episode(4, "2026-02-01", hasFile = false, monitored = true)
        )
        assertEquals(EpisodeStatus.MISSING, episodes[1].status(today, now))
        assertEquals(EpisodeStatus.UNMONITORED, episodes[2].status(today, now))
        assertEquals(EpisodeStatus.UNAIRED, episodes[3].status(today, now))
        val summary = summarizeEpisodes(episodes, today, now)
        assertEquals(1, summary.downloaded)
        assertEquals(3, summary.aired)
        assertEquals(1, summary.missing)
        assertFalse(summary.isComplete)
        assertEquals("Specials", seasonDisplayName(0))
        assertEquals("Season 2", seasonDisplayName(2))
    }

    @Test fun utcAirTimeWinsOverDate() {
        val ep = episode(1, "2026-01-10", hasFile = false, monitored = true).copy(airDateUtc = "2026-01-10T20:00:00Z")
        assertFalse(ep.hasAired(LocalDate.of(2026, 1, 10), Instant.parse("2026-01-10T12:00:00Z")))
        assertTrue(ep.hasAired(LocalDate.of(2026, 1, 10), Instant.parse("2026-01-10T21:00:00Z")))
    }

    @Test fun metadataLine() {
        assertEquals("2019 · 128 min · In Cinemas", movie(null).copy(status = "inCinemas").metadataLine())
    }

    private fun file(resolution: Int, name: String = "Bluray") = MovieFile(
        id = 1, relativePath = "a.mkv", path = "/m/a.mkv", size = 1, dateAdded = "", qualityName = name,
        videoCodec = "", audioCodec = "", audioChannels = "", resolution = "", releaseGroup = "",
        audioLanguages = "", subtitles = "", qualityResolution = resolution
    )

    private fun movie(file: MovieFile?) = Movie(
        id = 1, title = "M", originalTitle = "M", status = "released", overview = "", year = 2019,
        posterUrl = null, fanartUrl = null, hasFile = file != null, monitored = true, path = "", qualityProfileId = 1,
        tmdbId = 1, imdbId = null, runtime = 128, sizeOnDisk = 0, studio = "", genres = emptyList(),
        digitalRelease = null, physicalRelease = null, inCinemas = null, movieFile = file
    )

    private fun episode(n: Int, date: String, hasFile: Boolean, monitored: Boolean) = Episode(
        id = n, seriesId = 1, seasonNumber = 1, episodeNumber = n, title = "E$n", airDate = date,
        overview = "", hasFile = hasFile, monitored = monitored, grabbed = false
    )
}
