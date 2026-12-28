package com.example.mediamanager.widget

import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class UpcomingWidgetModelsTest {

    private val today = LocalDate.of(2026, 10, 10)

    private fun movie(id: Int, title: String, cinemas: String? = null, digital: String? = null) = Movie(
        id = id, title = title, originalTitle = title, status = "announced", overview = "", year = 2026,
        posterUrl = null, fanartUrl = null, hasFile = false, monitored = true, path = "",
        qualityProfileId = 1, tmdbId = id, imdbId = null, runtime = 0, sizeOnDisk = 0, studio = "",
        genres = emptyList(), digitalRelease = digital, physicalRelease = null, inCinemas = cinemas
    )

    private fun episode(id: Int, seriesId: Int, airDate: String?) = SonarrCalendarEpisode(
        id = id, seriesId = seriesId, seriesTitle = "Severance", seasonNumber = 2, episodeNumber = 3,
        episodeTitle = "Who Is Alive?", airDate = airDate, posterUrl = null
    )

    @Test
    fun `builds sorted events within the next 30 days`() {
        val events = UpcomingWidgetBuilder.build(
            movies = listOf(
                movie(1, "Dune", cinemas = "2026-10-13T00:00:00Z", digital = "2026-12-01T00:00:00Z"),
                movie(2, "Old", cinemas = "2026-10-01T00:00:00Z")
            ),
            episodes = listOf(episode(10, 99, "2026-10-11T01:00:00Z"), episode(11, 99, null)),
            today = today,
            zone = ZoneOffset.UTC
        )

        assertEquals(listOf("Severance S02E03", "Dune"), events.map { it.title })
        assertEquals("mediamanager://tvshow/99", events[0].deepLink)
        assertEquals("mediamanager://movie/1", events[1].deepLink)
        assertEquals("In Theaters", events[1].releaseType)
    }

    @Test
    fun `display text mirrors iOS countdown`() {
        fun event(daysAhead: Long) = UpcomingWidgetEvent("x", "t", today.plusDays(daysAhead).toEpochDay(), true, "", 1)
        assertEquals("Released", event(-1).displayText(today))
        assertEquals("Today", event(0).displayText(today))
        assertEquals("Tomorrow", event(1).displayText(today))
        assertEquals("In 6 days", event(6).displayText(today))
        assertEquals(event(7).date.format(java.time.format.DateTimeFormatter.ofPattern("MMM d")), event(7).displayText(today))
    }

    @Test
    fun `filters apply like iOS ReleaseWidgetFilter`() {
        val events = listOf(
            UpcomingWidgetEvent("m", "M", 1, true, "", 1),
            UpcomingWidgetEvent("t", "T", 1, false, "", 2)
        )
        assertEquals(2, UpcomingWidgetFilter.ALL.apply(events).size)
        assertEquals("m", UpcomingWidgetFilter.MOVIES.apply(events).single().id)
        assertEquals("t", UpcomingWidgetFilter.SHOWS.apply(events).single().id)
        assertEquals(UpcomingWidgetFilter.ALL, UpcomingWidgetFilter.fromName("bogus"))
    }

    @Test
    fun `snapshot json round trips and drops past events`() {
        val snapshot = UpcomingWidgetSnapshot(
            isConfigured = true,
            events = listOf(
                UpcomingWidgetEvent("a", "Past", today.minusDays(1).toEpochDay(), true, "Digital Release", 3),
                UpcomingWidgetEvent("b", "Future", today.plusDays(2).toEpochDay(), false, "New Episode", 4)
            ),
            updatedAtMillis = 42
        )
        val decoded = UpcomingWidgetSnapshot.fromJson(snapshot.toJson())!!
        assertEquals(snapshot, decoded)
        assertEquals(listOf("Future"), decoded.upcoming(today).map { it.title })
        assertNull(UpcomingWidgetSnapshot.fromJson("not json"))
    }

    @Test
    fun `parseDay accepts instants and plain dates`() {
        assertEquals(LocalDate.of(2026, 10, 15), UpcomingWidgetBuilder.parseDay("2026-10-15", ZoneOffset.UTC))
        assertEquals(LocalDate.of(2026, 10, 14), UpcomingWidgetBuilder.parseDay("2026-10-15T02:00:00Z", ZoneOffset.ofHours(-5)))
        assertNull(UpcomingWidgetBuilder.parseDay("", ZoneOffset.UTC))
    }

    @Test
    fun `caps movies and episodes independently so many episodes do not starve movies widget`() {
        val episodes = (1..25).map { idx ->
            episode(idx, 100 + idx, "2026-10-11T01:00:00Z")
        }
        val movies = (1..3).map { idx ->
            movie(idx, "Movie $idx", digital = "2026-10-25T00:00:00Z")
        }

        val events = UpcomingWidgetBuilder.build(movies, episodes, today, ZoneOffset.UTC)

        assertEquals(20, UpcomingWidgetFilter.SHOWS.apply(events).size)
        assertEquals(3, UpcomingWidgetFilter.MOVIES.apply(events).size)
        assertEquals(23, events.size)
    }

    @Test
    fun `retainPreviousEvents preserves healthy events for failed service and drops past ones`() {
        val previous = UpcomingWidgetSnapshot(
            isConfigured = true,
            events = listOf(
                UpcomingWidgetEvent("m-past", "Old Movie", today.minusDays(1).toEpochDay(), true, "Digital Release", 1),
                UpcomingWidgetEvent("m-future", "Future Movie", today.plusDays(3).toEpochDay(), true, "Digital Release", 2),
                UpcomingWidgetEvent("e-future", "Future Ep", today.plusDays(2).toEpochDay(), false, "New Episode", 3)
            )
        )

        val retainedMovies = UpcomingWidgetBuilder.retainPreviousEvents(previous, isMovie = true, today = today)
        assertEquals(listOf("m-future"), retainedMovies.map { it.id })
    }
}
