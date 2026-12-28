package com.example.mediamanager.car

import com.example.mediamanager.data.local.datastore.ApiSettings

internal enum class CarMediaType(
    val displayName: String,
    val serviceName: String,
    val searchHint: String
) {
    MOVIE("Movie", "Radarr", "Movie title"),
    TV_SHOW("TV Show", "Sonarr", "TV show title")
}

internal data class CarSearchResult(
    val mediaType: CarMediaType,
    val sourceId: Int,
    val existingLibraryId: Int?,
    val title: String,
    val year: Int?,
    val secondaryText: String?
) {
    val isAlreadyAdded: Boolean
        get() = existingLibraryId != null && existingLibraryId > 0

    companion object {
        fun fromPayload(
            mediaType: CarMediaType,
            payload: Map<String, Any?>
        ): CarSearchResult? {
            val title = payload["title"]?.toString()?.trim().orEmpty()
            if (title.isBlank()) return null

            val sourceId = when (mediaType) {
                CarMediaType.MOVIE -> payload["tmdbId"].asInt()
                CarMediaType.TV_SHOW -> payload["tvdbId"].asInt()
            } ?: return null

            val year = payload["year"].asInt()?.takeIf { it > 0 }
            val existingId = payload["id"].asInt()?.takeIf { it > 0 }
            val secondary = when (mediaType) {
                CarMediaType.MOVIE -> null
                CarMediaType.TV_SHOW -> payload["network"]?.toString()?.takeIf { it.isNotBlank() }
            }

            return CarSearchResult(
                mediaType = mediaType,
                sourceId = sourceId,
                existingLibraryId = existingId,
                title = title,
                year = year,
                secondaryText = secondary
            )
        }
    }
}

internal data class CarAddReadiness(
    val isReady: Boolean,
    val description: String,
    val setupMessage: String
)

internal fun ApiSettings.addReadiness(mediaType: CarMediaType): CarAddReadiness {
    return when (mediaType) {
        CarMediaType.MOVIE -> when {
            !isRadarrConfigured -> CarAddReadiness(
                isReady = false,
                description = "Set up Radarr on your phone",
                setupMessage = "Open Dragon Media on your phone and configure Radarr in Settings."
            )
            movieAddDefaults.qualityProfileId == null || movieAddDefaults.rootFolderPath.isBlank() ->
                CarAddReadiness(
                    isReady = false,
                    description = "Save movie add defaults on your phone",
                    setupMessage = "Add a movie once in the phone app and save a quality profile and root folder for Android Auto."
                )
            else -> CarAddReadiness(
                isReady = true,
                description = "Voice search and add with saved defaults",
                setupMessage = ""
            )
        }
        CarMediaType.TV_SHOW -> when {
            !isSonarrConfigured -> CarAddReadiness(
                isReady = false,
                description = "Set up Sonarr on your phone",
                setupMessage = "Open Dragon Media on your phone and configure Sonarr in Settings."
            )
            seriesAddDefaults.qualityProfileId == null || seriesAddDefaults.rootFolderPath.isBlank() ->
                CarAddReadiness(
                    isReady = false,
                    description = "Save TV show add defaults on your phone",
                    setupMessage = "Add a TV show once in the phone app and save a quality profile and root folder for Android Auto."
                )
            else -> CarAddReadiness(
                isReady = true,
                description = "Voice search and add with saved defaults",
                setupMessage = ""
            )
        }
    }
}

private fun Any?.asInt(): Int? = when (this) {
    is Int -> this
    is Number -> toInt()
    is String -> toIntOrNull()
    else -> null
}
