package com.example.mediamanager.domain.operations

import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.ArrayState
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ContainerState
import com.example.mediamanager.domain.model.OperationActionType
import com.example.mediamanager.domain.model.OperationsPreferences
import com.example.mediamanager.domain.model.QueueProgressState
import com.example.mediamanager.domain.model.ServerStatus
import com.example.mediamanager.domain.model.UnraidArray
import com.example.mediamanager.domain.model.UnraidContainer
import com.example.mediamanager.domain.model.UnraidDisk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OperationsAnalyzerTest {
    private val preferences = OperationsPreferences()

    @Test
    fun `failed arr queue item includes blocklist and detail actions`() {
        val item = ArrQueueItem(
            id = 41,
            service = "Radarr",
            title = "Example Movie",
            status = "completed",
            trackedStatus = "importBlocked",
            size = 1_000,
            sizeLeft = 0,
            timeLeft = "0:00:00",
            movieId = 9
        )

        val result = OperationsAnalyzer.analyzeArrQueue(
            service = "Radarr",
            items = listOf(item),
            preferences = preferences,
            runtime = AlertRuntimeState(),
            now = 100_000L
        )

        assertEquals(1, result.issues.size)
        assertEquals(AlertType.DOWNLOAD_FAILURE, result.issues.single().type)
        assertTrue(result.issues.single().actions.any { it.type == OperationActionType.BLOCKLIST })
        assertTrue(result.issues.single().actions.any { it.type == OperationActionType.OPEN_DETAIL })
    }

    @Test
    fun `unchanged active queue item becomes stalled at configured threshold`() {
        val item = ArrQueueItem(
            id = 7,
            service = "Sonarr",
            title = "Episode",
            status = "downloading",
            trackedStatus = "ok",
            size = 2_000,
            sizeLeft = 1_000,
            timeLeft = "1:00:00",
            seriesId = 2,
            episodeId = 13
        )
        val thresholdMinutes = preferences.rule(AlertType.DOWNLOAD_STALLED).threshold
        val now = 10_000_000L
        val runtime = AlertRuntimeState(
            queueProgress = mapOf(
                "sonarr:7" to QueueProgressState(
                    remainingBytes = 1_000,
                    observedAtMillis = now - thresholdMinutes * 60_000L
                )
            )
        )

        val result = OperationsAnalyzer.analyzeArrQueue("Sonarr", listOf(item), preferences, runtime, now)

        assertEquals(AlertType.DOWNLOAD_STALLED, result.issues.single().type)
        assertEquals(thresholdMinutes, result.issues.single().value)
    }

    @Test
    fun `server analysis reports low space hot disk parity and stopped container`() {
        val status = ServerStatus(
            systemInfo = null,
            array = UnraidArray(
                state = ArrayState.STOPPED,
                totalCapacity = 100,
                usedCapacity = 95,
                usedPercent = 95,
                parityStatus = "DISK_INVALID",
                isParityValid = false,
                disks = listOf(
                    UnraidDisk("disk1", 100, "100 B", 55, "DISK_OK")
                )
            ),
            containers = listOf(
                UnraidContainer(
                    id = "server:abc",
                    name = "radarr",
                    image = "radarr:latest",
                    state = ContainerState.EXITED,
                    status = "Exited",
                    autoStart = true
                )
            )
        )

        val issues = OperationsAnalyzer.analyzeServer(status, preferences, now = 123L)

        assertTrue(issues.any { it.type == AlertType.LOW_DISK_SPACE })
        assertTrue(issues.any { it.type == AlertType.HIGH_DISK_TEMPERATURE })
        assertTrue(issues.any { it.type == AlertType.PARITY_WARNING })
        val containerIssue = issues.firstOrNull { it.type == AlertType.CONTAINER_WARNING }
        assertNotNull(containerIssue)
        assertTrue(containerIssue!!.actions.any { it.type == OperationActionType.RESTART })
    }

    @Test
    fun `count issues honor individual thresholds`() {
        val below = OperationsAnalyzer.countIssue(
            type = AlertType.SUBTITLE_PROBLEM,
            count = 4,
            title = "Subtitle gaps",
            message = "4 gaps",
            service = "Bazarr",
            route = "downloads",
            preferences = preferences,
            now = 1L
        )
        val atThreshold = OperationsAnalyzer.countIssue(
            type = AlertType.SUBTITLE_PROBLEM,
            count = 5,
            title = "Subtitle gaps",
            message = "5 gaps",
            service = "Bazarr",
            route = "downloads",
            preferences = preferences,
            now = 1L
        )

        assertEquals(null, below)
        assertNotNull(atThreshold)
    }
}
