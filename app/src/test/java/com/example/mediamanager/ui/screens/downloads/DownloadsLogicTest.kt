package com.example.mediamanager.ui.screens.downloads

import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.domain.model.QueueStatus
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsPollingPolicyTest {
    @Test fun pollsOnlyWhenEveryConditionHolds() {
        assertTrue(DownloadsPollingPolicy.shouldPoll(true, true, true, true))
        // Each condition alone disables polling.
        assertFalse(DownloadsPollingPolicy.shouldPoll(false, true, true, true))
        assertFalse(DownloadsPollingPolicy.shouldPoll(true, false, true, true))
        assertFalse(DownloadsPollingPolicy.shouldPoll(true, true, false, true))
        assertFalse(DownloadsPollingPolicy.shouldPoll(true, true, true, false))
        assertEquals(5_000L, DownloadsPollingPolicy.REFRESH_INTERVAL_MS)
    }

    @Test fun exhaustiveTruthTableHasExactlyOnePollingRow() {
        val values = listOf(true, false)
        val polling = values.flatMap { a -> values.flatMap { b -> values.flatMap { c -> values.map { d ->
            DownloadsPollingPolicy.shouldPoll(a, b, c, d)
        } } } }
        assertEquals(1, polling.count { it })
    }
}

class DownloadsSummaryMapperTest {
    private fun download(id: String, progress: Float = 0.5f, timeLeft: String = "0:10:00") =
        Download(id, "Name $id", DownloadStatus.DOWNLOADING, progress, "1 GB", "512 MB", "", "", "movies", timeLeft = timeLeft)

    @Test fun hiddenWhenNotConfigured() {
        assertEquals(DownloadsSummaryState.Hidden, DownloadsSummaryMapper.map(false, null, null))
    }

    @Test fun loadingBeforeFirstFetchAndUnavailableOnError() {
        assertEquals(DownloadsSummaryState.Loading, DownloadsSummaryMapper.map(true, null, null))
        val queue = QueueStatus(false, "", "", "", listOf(download("1")))
        assertEquals(
            DownloadsSummaryState.Unavailable(DownloadsSummaryMapper.UNAVAILABLE_MESSAGE),
            DownloadsSummaryMapper.map(true, queue, "boom")
        )
    }

    @Test fun emptyRunningQueueIsIdleButEmptyPausedQueueIsExpanded() {
        assertEquals(DownloadsSummaryState.Idle, DownloadsSummaryMapper.map(true, QueueStatus(false, "", "", "", emptyList()), null))
        val paused = DownloadsSummaryMapper.map(true, QueueStatus(true, "", "", "", emptyList()), null)
        assertEquals(DownloadsSummaryState.Active(isPaused = true, items = emptyList(), totalCount = 0), paused)
    }

    @Test fun activeShowsAtMostFourItemsWithClampedProgress() {
        val downloads = (1..6).map { download("$it") } + download("bad", progress = 3f)
        val state = DownloadsSummaryMapper.map(true, QueueStatus(false, "", "", "", downloads), null) as DownloadsSummaryState.Active
        assertEquals(4, state.items.size)
        assertEquals(7, state.totalCount)
        assertEquals(50, state.items.first().percent)
        assertEquals("Downloading", state.items.first().status)
        assertEquals("0:10:00", state.items.first().timeLeft)
        val clamped = DownloadsSummaryMapper.map(true, QueueStatus(false, "", "", "", listOf(download("x", 3f))), null)
            as DownloadsSummaryState.Active
        assertEquals(100, clamped.items.single().percent)
        assertEquals(1f, clamped.items.single().progress)
    }
}

class DownloadsFormattingTest {
    @Test fun speedSwitchesBetweenKbAndMb() {
        assertEquals("512 KB/s", DownloadsFormatting.speed(512 * 1024))
        assertEquals("6.4 MB/s", DownloadsFormatting.speed((6.4 * 1024 * 1024).toLong()))
    }

    @Test fun durationMatchesIos() {
        assertEquals("45s", DownloadsFormatting.duration(45))
        assertEquals("12m", DownloadsFormatting.duration(12 * 60 + 5))
        assertEquals("1h 5m", DownloadsFormatting.duration(3600 + 5 * 60))
        assertEquals("0s", DownloadsFormatting.duration(-3))
    }

    @Test fun megabytes() {
        assertEquals("512 MB", DownloadsFormatting.megabytes(512.0))
        assertEquals("1.50 GB", DownloadsFormatting.megabytes(1536.0))
        assertEquals("0 MB", DownloadsFormatting.megabytes(Double.NaN))
    }

    @Test fun completedDateIsRelative() {
        val now = Instant.parse("2026-10-10T18:00:00Z")
        val zone = ZoneOffset.UTC
        assertEquals("Today 3:04 PM", DownloadsFormatting.completedDate(Instant.parse("2026-10-10T15:04:00Z").epochSecond, now, zone, Locale.US))
        assertEquals("Yesterday", DownloadsFormatting.completedDate(Instant.parse("2026-10-09T15:04:00Z").epochSecond, now, zone, Locale.US))
        assertEquals("Mar 4", DownloadsFormatting.completedDate(Instant.parse("2026-03-04T15:04:00Z").epochSecond, now, zone, Locale.US))
    }

    @Test fun percentClamps() {
        assertEquals(0, DownloadsFormatting.percent(Float.NaN))
        assertEquals(100, DownloadsFormatting.percent(2f))
        assertEquals(42, DownloadsFormatting.percent(0.425f))
    }
}
