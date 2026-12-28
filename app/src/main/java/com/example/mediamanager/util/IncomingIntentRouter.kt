package com.example.mediamanager.util

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * Holds a backup file the user opened from another app (ACTION_VIEW on a `.mediabackup`) until the
 * Settings screen consumes it and starts the restore flow.
 */
object PendingBackupImport {
    private val _uri = MutableStateFlow<Uri?>(null)
    val uri: StateFlow<Uri?> = _uri.asStateFlow()

    fun offer(uri: Uri) {
        _uri.value = uri
    }

    fun consume(): Uri? = _uri.getAndUpdate { null }
}

/** Maps incoming launcher / Assistant / file intents onto the app's `mediamanager://` deep links. */
object IncomingIntentRouter {
    const val SETTINGS_DEEP_LINK = "mediamanager://settings"
    const val LIBRARY_DEEP_LINK = "mediamanager://library"
    private const val EXTRA_FEATURE = "feature"

    /**
     * Maps an App Actions `actions.intent.OPEN_APP_FEATURE` feature name (or synonym) to a deep link.
     */
    fun deepLinkForFeature(feature: String?): String? {
        val normalized = feature?.trim()?.lowercase().orEmpty()
        if (normalized.isEmpty()) return null
        return when {
            normalized in setOf("library", "library assistant", "search", "search library", "library search") -> LIBRARY_DEEP_LINK
            "movie" in normalized && "add" in normalized || normalized == "radarr" -> "mediamanager://add/movie"
            ("tv" in normalized || "series" in normalized || "show" in normalized) && "add" in normalized ||
                normalized == "sonarr" -> "mediamanager://add/tv"
            "download" in normalized || "queue" in normalized -> "mediamanager://downloads"
            "calendar" in normalized || "upcoming" in normalized || "coming soon" in normalized -> "mediamanager://calendar"
            "server" in normalized || "unraid" in normalized -> "mediamanager://server"
            "setting" in normalized -> SETTINGS_DEEP_LINK
            else -> null
        }
    }

    fun isBackupFileUri(uri: Uri?): Boolean =
        uri != null && (uri.scheme == "content" || uri.scheme == "file")

    /**
     * Returns a replacement intent the navigation graph understands, or null to keep [intent].
     * Opened backup files are queued in [PendingBackupImport] and routed to Settings.
     */
    fun rewrite(intent: Intent?): Intent? {
        if (intent == null) return null
        if (intent.action == Intent.ACTION_SEARCH) {
            val query = intent.getStringExtra(SearchManager.QUERY).orEmpty().trim().take(500)
            val uri = LIBRARY_DEEP_LINK.toUri().buildUpon().appendQueryParameter("query", query).build()
            return Intent(Intent.ACTION_VIEW, uri)
        }
        if (intent.action != Intent.ACTION_VIEW) return null
        val data = intent.data
        if (isBackupFileUri(data)) {
            PendingBackupImport.offer(data!!)
            return Intent(Intent.ACTION_VIEW, SETTINGS_DEEP_LINK.toUri())
        }
        if (data == null) {
            val link = deepLinkForFeature(intent.getStringExtra(EXTRA_FEATURE)) ?: return null
            return Intent(Intent.ACTION_VIEW, link.toUri())
        }
        return null
    }
}
