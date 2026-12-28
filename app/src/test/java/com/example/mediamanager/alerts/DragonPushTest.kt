package com.example.mediamanager.alerts

import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import org.junit.Assert.*
import org.junit.Test

class DragonPushTest {
    @Test fun unknownEventsAndArbitraryTextAreNeverDisplayed() {
        assertNull(pushIssue("unknown", "Sonarr"))
        val issue = requireNotNull(pushIssue("ManualInteractionRequired", "arbitrary title"))
        assertEquals("Dragon Media Manager", issue.title)
        assertEquals(OperationSeverity.WARNING, issue.severity)
        assertEquals("mediamanager://downloads/activity", issue.notificationRoute())
    }

    @Test fun notificationsOpenRelevantDestination() {
        val issue = requireNotNull(pushIssue("Grab", "Radarr"))
        assertEquals("mediamanager://downloads/activity", issue.notificationRoute())
        assertEquals("mediamanager://downloads/history", issue.copy(id = "scheduled", type = AlertType.DOWNLOAD_COMPLETE).notificationRoute())
        assertEquals("mediamanager://downloads/cutoff", issue.copy(id = "scheduled", type = AlertType.CUTOFF_UNMET).notificationRoute())
        assertEquals("mediamanager://downloads/imports", pushIssue("Download", "Radarr")?.notificationRoute())
        assertEquals("mediamanager://downloads/imports", pushIssue("Import", "Sonarr")?.notificationRoute())
        assertEquals("mediamanager://downloads/activity", pushIssue("Test", "Dragon")?.notificationRoute())
        assertEquals("mediamanager://operations", pushIssue("Health", "Sonarr")?.notificationRoute())
    }
}
