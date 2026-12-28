package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.ArrActivityRecordDto
import com.example.mediamanager.data.remote.dto.ArrQueueStatusMessageDto
import com.example.mediamanager.data.remote.dto.sabnzbd.QueueDto
import com.example.mediamanager.data.remote.dto.sabnzbd.WarningsResponseDto
import com.example.mediamanager.domain.model.ArrActivityFormatter
import com.example.mediamanager.domain.model.ArrActivityRecord
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.SabWarningLevel
import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsMappersTest {
    private val gson = Gson()

    @Test fun warningsDecodeObjectsAndLegacyStrings() {
        val dto = gson.fromJson(
            """{"warnings":[{"type":"ERROR","text":"Disk full","time":1700000000},
               "Legacy warning",{"type":"INFO","text":"","time":1},{"text":"No type","time":"5"}]}""",
            WarningsResponseDto::class.java
        )
        val warnings = dto.toDomain()
        assertEquals(3, warnings.size)
        assertEquals(SabWarningLevel.ERROR, warnings[0].level)
        assertEquals(1_700_000_000L, warnings[0].time)
        assertEquals("Legacy warning", warnings[1].text)
        assertEquals(SabWarningLevel.WARNING, warnings[1].level)
        assertEquals(5L, warnings[2].time)
        assertEquals(SabWarningLevel.WARNING, warnings[2].level)
    }

    @Test fun queueParsesSpeedAndSlotSizes() {
        val queue = gson.fromJson(
            """{"paused":false,"kbpersec":"2048.0","speed":"2.0 M","timeleft":"0:10:00","sizeleft":"1 GB",
               "slots":[{"nzo_id":"a","filename":"File","status":"Downloading","percentage":"25",
               "mb":"1,024.0","mbleft":"768","timeleft":"0:05:00","cat":"tv"}]}""",
            QueueDto::class.java
        ).toDomain()
        assertEquals(2048L * 1024, queue.speedBytesPerSec)
        val slot = queue.downloads.single()
        assertEquals(1024.0, slot.totalMb, 0.001)
        assertEquals(768.0, slot.leftMb, 0.001)
        assertEquals("0:05:00", slot.timeLeft)
        assertEquals(0.25f, slot.progress, 0.001f)
        assertEquals(0.0, parseSabNumber("garbage"), 0.0)
        assertEquals(0.0, parseSabNumber("-4"), 0.0)
    }

    @Test fun activityRecordFallsBackToDataFields() {
        val dto = ArrActivityRecordDto(
            id = 1, movieId = 3, seriesId = null, episodeId = null, sourceTitle = "  ", date = null,
            eventType = "downloadFailed", indexer = null, message = null,
            data = JsonParser.parseString("""{"indexer":"NZBgeek","message":"Bad CRC"}""").asJsonObject
        )
        val record = dto.toActivityRecord("Radarr")
        assertEquals("Unknown release", record.displayTitle)
        assertEquals("NZBgeek", record.indexer)
        assertEquals("Bad CRC", record.message)
        assertEquals("Failed", record.eventLabel)
    }

    @Test fun statusMessagesFlattenTitlesAndDetails() {
        val lines = listOf(
            ArrQueueStatusMessageDto("Release.Name", listOf("No files found", "Release.Name")),
            ArrQueueStatusMessageDto(null, listOf("Sample detected", "No files found"))
        ).toStatusLines()
        assertEquals(listOf("Release.Name", "No files found", "Sample detected"), lines)
        assertTrue((null as List<ArrQueueStatusMessageDto>?).toStatusLines().isEmpty())
    }
}

class ArrActivityFormatterTest {
    @Test fun eventLabels() {
        assertEquals("Grabbed", ArrActivityFormatter.eventLabel("grabbed"))
        assertEquals("Imported", ArrActivityFormatter.eventLabel("downloadFolderImported"))
        assertEquals("Imported", ArrActivityFormatter.eventLabel("seriesFolderImported"))
        assertEquals("Failed", ArrActivityFormatter.eventLabel("downloadFailed"))
        assertEquals("Deleted", ArrActivityFormatter.eventLabel("movieFileDeleted"))
        assertEquals("Deleted", ArrActivityFormatter.eventLabel("episodeFileDeleted"))
        assertEquals("Renamed", ArrActivityFormatter.eventLabel("movieFileRenamed"))
        assertEquals("Blocked", ArrActivityFormatter.eventLabel(null))
        assertEquals("Some New Event", ArrActivityFormatter.eventLabel("someNewEvent"))
    }

    @Test fun mergeSortsNewestFirstAcrossServices() {
        fun rec(id: Int, service: String, date: String?) = ArrActivityRecord(id, service, "t$id", date, "grabbed", null, null)
        val radarr = listOf(rec(1, "Radarr", "2026-01-01T10:00:00Z"), rec(2, "Radarr", null))
        val sonarr = listOf(rec(3, "Sonarr", "2026-01-02T10:00:00.123Z"), rec(4, "Sonarr", "2025-12-31T23:00:00+01:00"))
        assertEquals(listOf(3, 1, 4, 2), ArrActivityFormatter.mergeByDate(radarr, sonarr).map { it.id })
    }

    @Test fun parsesIsoDates() {
        assertEquals(0L, ArrActivityFormatter.parseDateMillis("1970-01-01T00:00:00Z"))
        assertEquals(3_600_000L, ArrActivityFormatter.parseDateMillis("1970-01-01T02:00:00+01:00"))
        assertNull(ArrActivityFormatter.parseDateMillis("not a date"))
    }

    @Test fun queueItemStatusHelpers() {
        val item = ArrQueueItem(1, "Radarr", "t", "downloading", "warning", 100, 25, "", trackedState = "importPending")
        assertTrue(item.hasIssue)
        assertEquals("Import Pending", item.statusDisplay)
        assertFalse(item.copy(trackedStatus = "ok").hasIssue)
        assertEquals("Downloading", item.copy(trackedState = "").statusDisplay)
    }
}
