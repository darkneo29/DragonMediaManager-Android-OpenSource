package com.example.mediamanager.util

object Constants {
    const val DATASTORE_NAME = "media_manager_settings"

    const val CONNECT_TIMEOUT_SECONDS = 30L
    const val READ_TIMEOUT_SECONDS = 30L
    const val WRITE_TIMEOUT_SECONDS = 30L

    const val DOWNLOADS_REFRESH_INTERVAL_MS = 5000L

    object Cache {
        const val LIBRARY_TTL_MS = 5 * 60 * 1000L      // 5 minutes for movies/series lists
        const val TMDB_TTL_MS = 15 * 60 * 1000L       // 15 minutes for TMDB data (less volatile)
        const val PROFILES_TTL_MS = 30 * 60 * 1000L   // 30 minutes for quality profiles/root folders

        // Cache key prefixes
        const val KEY_PREFIX_RADARR = "radarr:"
        const val KEY_PREFIX_SONARR = "sonarr:"
        const val KEY_PREFIX_TMDB = "tmdb:"
    }
}
