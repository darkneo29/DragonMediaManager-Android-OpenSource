package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * User-facing messages for add-option load failures (port of iOS `AddOptionsFailure`).
 * Repositories surface errors as strings, so connection failures are recognised from the
 * OkHttp / java.net exception text they embed.
 */
object AddOptionsFailure {
    private val connectionMarkers = listOf(
        "unable to resolve host",
        "failed to connect",
        "connection refused",
        "connect timed out",
        "timeout",
        "timed out",
        "no route to host",
        "network is unreachable",
        "software caused connection abort",
        "connection reset",
        "unexpected end of stream",
        "cleartext",
        "no address associated"
    )

    fun isConnectionError(message: String?): Boolean {
        val text = message?.lowercase() ?: return false
        return connectionMarkers.any { it in text }
    }

    /** "Cannot reach X…" for network failures, otherwise null. */
    fun connectionMessage(message: String?, server: String): String? =
        if (isConnectionError(message)) {
            "Cannot reach $server. Check your connection and that the server is running, then retry."
        } else {
            null
        }

    fun message(error: String?, server: String): String =
        connectionMessage(error, server)
            ?: "Could not load $server profiles or root folders: ${error?.takeIf { it.isNotBlank() } ?: "Unknown error"}"

    fun missingOptions(server: String, profilesEmpty: Boolean, foldersEmpty: Boolean): String? =
        if (profilesEmpty || foldersEmpty) {
            "Set up a quality profile and root folder in $server, then retry."
        } else {
            null
        }

    /** Message for a failed add request (iOS QuickAdd error mapping). */
    fun addFailureMessage(error: String?, server: String, mediaNoun: String): String {
        val text = error.orEmpty()
        return when {
            text.contains("already", ignoreCase = true) || text.contains("exists", ignoreCase = true) ->
                "${mediaNoun.replaceFirstChar { it.uppercase() }} already in library"
            else -> connectionMessage(text, server)
                ?: text.ifBlank { "Failed to add $mediaNoun" }
        }
    }
}

/** Result of loading profiles, root folders and tags for an add flow. */
data class AddOptionsLoad(
    val qualityProfiles: List<QualityProfile> = emptyList(),
    val rootFolders: List<RootFolder> = emptyList(),
    /** Null when tags failed to load (saved tag defaults are then preserved). */
    val tags: List<MediaTag>? = null,
    val errorMessage: String? = null
) {
    val tagsUnavailable: Boolean get() = errorMessage == null && tags == null
}

/**
 * Loads add options in parallel. A cached-but-empty profile/folder list (e.g. cached while the
 * server was misconfigured) is re-fetched once with `forceRefresh = true`, which also replaces
 * the stale cache entry. Retry passes [forceRefresh] = true to bypass the cache entirely.
 */
suspend fun loadAddOptions(
    server: String,
    forceRefresh: Boolean,
    profiles: suspend (forceRefresh: Boolean) -> Resource<List<QualityProfile>>,
    folders: suspend (forceRefresh: Boolean) -> Resource<List<RootFolder>>,
    tags: suspend (forceRefresh: Boolean) -> Resource<List<MediaTag>>
): AddOptionsLoad = coroutineScope {
    val profilesDeferred = async { profiles(forceRefresh) }
    val foldersDeferred = async { folders(forceRefresh) }
    val tagsDeferred = async { tags(forceRefresh) }
    var profileResult = profilesDeferred.await()
    var folderResult = foldersDeferred.await()
    val tagResult = tagsDeferred.await()

    if (!forceRefresh) {
        if (profileResult is Resource.Success && profileResult.data.isNullOrEmpty()) {
            profileResult = profiles(true)
        }
        if (folderResult is Resource.Success && folderResult.data.isNullOrEmpty()) {
            folderResult = folders(true)
        }
    }

    val loadError = (profileResult as? Resource.Error)?.message
        ?: (folderResult as? Resource.Error)?.message
    if (profileResult is Resource.Error || folderResult is Resource.Error) {
        return@coroutineScope AddOptionsLoad(errorMessage = AddOptionsFailure.message(loadError, server))
    }

    val loadedProfiles = profileResult.data.orEmpty()
    val loadedFolders = folderResult.data.orEmpty()
    AddOptionsLoad(
        qualityProfiles = loadedProfiles,
        rootFolders = loadedFolders,
        tags = (tagResult as? Resource.Success)?.data,
        errorMessage = AddOptionsFailure.missingOptions(
            server = server,
            profilesEmpty = loadedProfiles.isEmpty(),
            foldersEmpty = loadedFolders.isEmpty()
        )
    )
}

/** Shared options state for add screens, Quick Add and Add Defaults. */
data class AddOptionsState<O>(
    val options: O,
    val qualityProfiles: List<QualityProfile> = emptyList(),
    val rootFolders: List<RootFolder> = emptyList(),
    val tags: List<MediaTag> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val tagsUnavailable: Boolean = false
) {
    /** Add is disabled until profiles and root folders have loaded successfully. */
    val canAdd: Boolean
        get() = !isLoading && errorMessage == null && qualityProfiles.isNotEmpty() && rootFolders.isNotEmpty()
}
