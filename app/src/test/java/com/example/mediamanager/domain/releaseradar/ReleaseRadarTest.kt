package com.example.mediamanager.domain.releaseradar

import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseRadarTest {

    private val today = LocalDate.of(2026, 10, 10)

    private fun movie(
        id: Int,
        title: String = "Movie $id",
        monitored: Boolean = true,
        status: String = "released",
        inCinemas: String? = null,
        digital: String? = null,
        physical: String? = null,
        added: String? = null
    ) = Movie(
        id = id, title = title, originalTitle = title, status = status, overview = "", year = 2026,
        posterUrl = "p$id", fanartUrl = null, hasFile = false, monitored = monitored, path = "",
        qualityProfileId = 1, tmdbId = id * 10, imdbId = null, runtime = 0, sizeOnDisk = 0, studio = "",
        genres = emptyList(), digitalRelease = digital, physicalRelease = physical, inCinemas = inCinemas,
        added = added
    )

    private fun series(
        id: Int,
        title: String = "Show $id",
        monitored: Boolean = true,
        nextAiring: String? = null,
        network: String = "HBO",
        added: String? = null
    ) = Series(
        id = id, title = title, status = "continuing", overview = "", network = network, year = 2020,
        posterUrl = "s$id", bannerUrl = null, seasons = emptyList(), monitored = monitored, path = "",
        qualityProfileId = 1, tvdbId = id * 100, episodeCount = 0, episodeFileCount = 0, sizeOnDisk = 0,
        nextAiring = nextAiring, firstAired = null, added = added
    )

    private fun event(id: Int, type: ReleaseEventType, date: LocalDate, title: String = "T$id") =
        ReleaseEvent(sourceId = id, type = type, title = title, year = 2026, date = date, posterUrl = null)

    @Test
    fun `movie events come from the three release dates of monitored movies only`() {
        val events = ReleaseRadar.eventsFromMovies(
            listOf(
                movie(1, inCinemas = "2026-10-12T00:00:00Z", digital = "2026-11-01T00:00:00Z", physical = "2026-12-01"),
                movie(2, monitored = false, digital = "2026-10-11T00:00:00Z")
            )
        )
        assertEquals(
            listOf(ReleaseEventType.THEATRICAL, ReleaseEventType.DIGITAL, ReleaseEventType.PHYSICAL),
            events.map { it.type }
        )
        assertTrue(events.all { it.sourceId == 1 })
        // Midnight-UTC release days keep their calendar date in any zone.
        assertEquals(LocalDate.of(2026, 10, 12), events.first().date)
    }

    @Test
    fun `calendar episodes convert air instants to the local day and format titles`() {
        val episodes = listOf(
            SonarrCalendarEpisode(5, 7, "Fallback", 2, 3, "The One", "2026-10-11T02:00:00Z", null),
            SonarrCalendarEpisode(6, 7, "Fallback", 2, 4, "", "2026-10-12", "poster")
        )
        val zone = ZoneId.of("America/Toronto")
        val events = ReleaseRadar.eventsFromCalendar(episodes, listOf(series(7, title = "Severance")), zone)
        assertEquals("Severance — S02E03 - The One", events[0].title)
        assertEquals(LocalDate.of(2026, 10, 10), events[0].date) // 22:00 local the previous evening
        assertEquals("s7", events[0].posterUrl)
        assertEquals("Severance — S02E04", events[1].title)
        assertEquals(LocalDate.of(2026, 10, 12), events[1].date)
        assertEquals(7, events[1].sourceId)
        assertEquals(5, events[0].episodeId)
    }

    @Test
    fun `window keeps today through thirty days ahead`() {
        val events = listOf(
            event(1, ReleaseEventType.DIGITAL, today.minusDays(1)),
            event(2, ReleaseEventType.DIGITAL, today),
            event(3, ReleaseEventType.DIGITAL, today.plusDays(30)),
            event(4, ReleaseEventType.DIGITAL, today.plusDays(31))
        )
        assertEquals(listOf(2, 3), ReleaseRadar.windowEvents(events, today).map { it.sourceId })
    }

    @Test
    fun `relative labels follow iOS wording`() {
        assertEquals("Released", ReleaseRadar.relativeDateLabel(today.minusDays(2), today, Locale.US))
        assertEquals("Today", ReleaseRadar.relativeDateLabel(today, today, Locale.US))
        assertEquals("Tomorrow", ReleaseRadar.relativeDateLabel(today.plusDays(1), today, Locale.US))
        assertEquals("In 7 days", ReleaseRadar.relativeDateLabel(today.plusDays(7), today, Locale.US))
        assertEquals("Oct 18, 2026", ReleaseRadar.relativeDateLabel(today.plusDays(8), today, Locale.US))
    }

    @Test
    fun `now available applies only to digital and physical releases today`() {
        assertTrue(ReleaseRadar.isNowAvailable(event(1, ReleaseEventType.DIGITAL, today), today))
        assertTrue(ReleaseRadar.isNowAvailable(event(1, ReleaseEventType.PHYSICAL, today), today))
        assertFalse(ReleaseRadar.isNowAvailable(event(1, ReleaseEventType.THEATRICAL, today), today))
        assertFalse(ReleaseRadar.isNowAvailable(event(1, ReleaseEventType.EPISODE, today), today))
        assertFalse(ReleaseRadar.isNowAvailable(event(1, ReleaseEventType.DIGITAL, today.plusDays(1)), today))
    }

    @Test
    fun `home items sort followed then now available then date then title and badge accordingly`() {
        val events = listOf(
            event(1, ReleaseEventType.THEATRICAL, today.plusDays(2), "B"),
            event(2, ReleaseEventType.THEATRICAL, today.plusDays(2), "A"),
            event(3, ReleaseEventType.DIGITAL, today, "Z"),
            event(4, ReleaseEventType.EPISODE, today.plusDays(9), "Show"),
            event(5, ReleaseEventType.THEATRICAL, today.plusDays(1), "C")
        )
        val selection = ReleaseRadarSelection(followedSeriesIds = setOf(4))
        val items = ReleaseRadar.homeItems(
            events, selection, today,
            showLabels = mapOf(4 to "Season Finale"), locale = Locale.US
        )
        assertEquals(listOf(4, 3, 5, 2, 1), items.map { it.event.sourceId })
        assertEquals("Following", items[0].badgeText)
        assertEquals("Oct 19, 2026 • Season Finale", items[0].subtitle)
        assertEquals("Now", items[1].badgeText)
        assertEquals("Today • Now Available", items[1].subtitle)
        assertEquals("Theaters", items[2].badgeText)
        assertEquals("Tomorrow • In Theaters", items[2].subtitle)
    }

    @Test
    fun `home items respect filters and the limit`() {
        val events = (1..20).map { event(it, ReleaseEventType.DIGITAL, today.plusDays(it.toLong())) } +
            event(99, ReleaseEventType.EPISODE, today)
        val selection = ReleaseRadarSelection(enabledFilters = setOf(ReleaseRadarFilter.TV_EPISODES))
        assertEquals(listOf(99), ReleaseRadar.homeItems(events, selection, today).map { it.event.sourceId })
        assertEquals(15, ReleaseRadar.homeItems(events, ReleaseRadarSelection(), today).size)
        assertEquals(12, ReleaseRadar.homeItems(events, ReleaseRadarSelection(), today, limit = 12).size)
    }

    @Test
    fun `subtitle reflects filters and follows`() {
        val window = listOf(event(1, ReleaseEventType.DIGITAL, today), event(2, ReleaseEventType.EPISODE, today))
        val hidden = ReleaseRadarSelection(enabledFilters = setOf(ReleaseRadarFilter.PHYSICAL))
        assertEquals(
            "Your current filters are hiding everything in the next 30 days",
            ReleaseRadar.subtitle(window, 0, hidden)
        )
        assertEquals(
            "1 followed release in the next 30 days",
            ReleaseRadar.subtitle(window, 2, ReleaseRadarSelection(followedMovieIds = setOf(1)))
        )
        assertEquals(
            "2 followed releases in the next 30 days",
            ReleaseRadar.subtitle(window, 2, ReleaseRadarSelection(followedMovieIds = setOf(1), followedSeriesIds = setOf(2)))
        )
        assertEquals("Upcoming releases from your monitored library", ReleaseRadar.subtitle(window, 2, ReleaseRadarSelection()))
    }

    @Test
    fun `section visibility and empty copy`() {
        assertFalse(ReleaseRadar.shouldShowSection(emptyList(), ReleaseRadarSelection()))
        assertTrue(ReleaseRadar.shouldShowSection(emptyList(), ReleaseRadarSelection(followedMovieIds = setOf(1))))
        assertTrue(ReleaseRadar.shouldShowSection(emptyList(), ReleaseRadarSelection(enabledFilters = setOf(ReleaseRadarFilter.DIGITAL))))
        assertEquals("No upcoming releases in the next 30 days", ReleaseRadar.emptyTitle(ReleaseRadarSelection()))
        assertEquals(
            "No releases match the current filters",
            ReleaseRadar.emptyTitle(ReleaseRadarSelection(enabledFilters = setOf(ReleaseRadarFilter.DIGITAL)))
        )
        assertEquals(
            "No followed releases in the next 30 days",
            ReleaseRadar.emptyTitle(ReleaseRadarSelection(followedSeriesIds = setOf(3)))
        )
    }

    @Test
    fun `the last enabled filter cannot be disabled`() {
        val one = ReleaseRadarSelection(enabledFilters = setOf(ReleaseRadarFilter.DIGITAL))
        assertNull(one.toggled(ReleaseRadarFilter.DIGITAL))
        assertEquals(
            setOf(ReleaseRadarFilter.DIGITAL, ReleaseRadarFilter.PHYSICAL),
            one.toggled(ReleaseRadarFilter.PHYSICAL)
        )
        assertEquals(3, ReleaseRadarSelection().toggled(ReleaseRadarFilter.THEATERS)!!.size)
    }

    private fun ep(season: Int, number: Int, airs: String?) = Episode(
        id = season * 100 + number, seriesId = 1, seasonNumber = season, episodeNumber = number, title = "",
        airDate = null, overview = "", hasFile = false, monitored = true, grabbed = false, airDateUtc = airs
    )

    @Test
    fun `followed show labels identify premieres and finales`() {
        val now = today.atStartOfDay().toInstant(ZoneOffset.UTC)
        assertEquals("Series Premiere", ReleaseRadar.followedShowLabel(listOf(ep(1, 1, "2026-10-12T01:00:00Z")), now))
        assertEquals(
            "Season Premiere",
            ReleaseRadar.followedShowLabel(listOf(ep(1, 10, "2025-01-01T00:00:00Z"), ep(2, 1, "2026-10-12T01:00:00Z")), now)
        )
        assertEquals(
            "Season Finale",
            ReleaseRadar.followedShowLabel(listOf(ep(2, 9, "2026-10-01T00:00:00Z"), ep(2, 10, "2026-10-12T00:00:00Z")), now)
        )
        assertEquals(
            "New Episode",
            ReleaseRadar.followedShowLabel(listOf(ep(2, 5, "2026-10-12T00:00:00Z"), ep(2, 10, "2026-12-12T00:00:00Z")), now)
        )
        assertEquals("New Episode", ReleaseRadar.followedShowLabel(listOf(ep(2, 5, "2025-10-12T00:00:00Z")), now))
    }

    @Test
    fun `coming soon and recently added library rows`() {
        val now = Instant.parse("2026-10-10T12:00:00Z")
        val movies = listOf(
            movie(1, status = "announced", added = "2026-01-01T00:00:00Z"),
            movie(2, status = "released", added = "2026-10-01T00:00:00Z"),
            movie(3, status = "inCinemas", monitored = false, added = "2025-01-01T00:00:00Z")
        )
        val shows = listOf(
            series(10, nextAiring = "2026-10-12T00:00:00Z", added = "2026-05-01T00:00:00Z"),
            series(11, nextAiring = "2026-10-01T00:00:00Z", network = "", added = "2026-09-01T00:00:00Z")
        )
        val coming = ReleaseRadar.comingSoonCards(movies, shows, now)
        assertEquals(listOf("movie-1", "show-10"), coming.map { it.key })
        assertEquals("HBO", coming[1].subtitle)

        val recent = ReleaseRadar.recentlyAddedCards(movies, shows)
        assertEquals(listOf("movie-2", "show-11", "show-10", "movie-1", "movie-3"), recent.map { it.key })
        assertEquals("2020", recent[1].subtitle) // blank network falls back to year
    }
}
