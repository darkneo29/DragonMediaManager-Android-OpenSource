package com.example.mediamanager.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.mediamanager.domain.model.AlertType
import com.example.mediamanager.domain.model.OperationSeverity
import com.example.mediamanager.domain.model.OperationsHistoryEntry
import com.example.mediamanager.domain.model.OperationsHistoryKind
import com.example.mediamanager.domain.model.OperationsIssue
import com.example.mediamanager.domain.model.QueueProgressState
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class OperationsDataStoreTest {

    private class CountingPreferences : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        val writes = AtomicInteger(0)

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            writes.incrementAndGet()
            return transform(data.value).also { data.value = it }
        }
    }

    @Test
    fun parsePreferencesIgnoresUnknownAlertTypeEnumKeysWithoutNpe() = runBlocking {
        val memory = CountingPreferences()
        memory.data.value = mutablePreferencesOf(
            stringPreferencesKey("operations_alert_preferences") to """
                {
                  "rules": {
                    "UNKNOWN_FUTURE_ALERT": {"enabled": true, "threshold": 3, "severity": "WARNING", "channel": "WARNINGS"},
                    "WANTED_MEDIA": {"type": "WANTED_MEDIA", "enabled": false, "threshold": 0, "severity": "INFO", "channel": "ACTIVITY"}
                  },
                  "quietHoursEnabled": true,
                  "quietHoursStart": 25,
                  "quietHoursEnd": -2
                }
            """.trimIndent()
        )
        val store = OperationsDataStore(memory, Gson())

        val prefs = store.getPreferences()
        assertNotNull(prefs.rules[AlertType.WANTED_MEDIA])
        assertEquals(false, prefs.rule(AlertType.WANTED_MEDIA).enabled)
        assertEquals(1, prefs.rule(AlertType.WANTED_MEDIA).threshold)
        assertEquals(23, prefs.quietHoursStart)
        assertEquals(0, prefs.quietHoursEnd)
    }

    @Test
    fun recordRefreshAndNotificationsBatchIntoSingleWrites() = runBlocking {
        val memory = CountingPreferences()
        val store = OperationsDataStore(memory, Gson())
        val issue = OperationsIssue(
            id = "issue-1",
            type = AlertType.ARR_HEALTH,
            severity = OperationSeverity.WARNING,
            title = "Health",
            message = "Check indexer",
            service = "Radarr",
            detectedAtMillis = 100L
        )

        store.recordRefresh(
            queueProgress = mapOf("radarr:1" to QueueProgressState(500L, 100L)),
            issues = listOf(issue)
        )
        assertEquals(1, memory.writes.get())
        assertTrue("issue-1" in store.getRuntimeState().activeIssueIds)
        assertEquals(1, store.history.first().size)

        val entries = listOf(
            OperationsHistoryEntry(
                id = "h1",
                timestampMillis = 200L,
                kind = OperationsHistoryKind.NOTIFICATION,
                severity = OperationSeverity.WARNING,
                title = "Health",
                message = "Notification sent",
                service = "Radarr",
                issueId = "issue-1"
            )
        )
        store.recordNotificationsAndUpdateRuntime(entries) { current ->
            current.copy(previousWantedCount = 4)
        }
        assertEquals(2, memory.writes.get())
        assertEquals(4, store.getRuntimeState().previousWantedCount)
        assertEquals(2, store.history.first().size)
    }
}
