package com.example.mediamanager.data.repository

import com.example.mediamanager.data.remote.ArrPaginationException
import com.example.mediamanager.util.Resource
import com.example.mediamanager.util.toApiError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * Runs a Radarr/Sonarr request that may span several pages. Request failures raised through
 * [bodyOrThrow] keep their server message; other exceptions are prefixed with [failure].
 */
internal suspend fun <T> arrRequest(
    serviceName: String,
    isConfigured: Boolean,
    failure: String,
    block: suspend () -> T
): Resource<T> {
    if (!isConfigured) return Resource.Error("$serviceName is not configured")
    return try {
        Resource.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: ArrPaginationException) {
        Resource.Error(e.message ?: failure)
    } catch (e: Exception) {
        Resource.Error("$failure: ${e.localizedMessage}")
    }
}

/** Returns the body of a successful response or throws [ArrPaginationException] with the API error. */
internal fun <T> Response<T>.bodyOrThrow(failure: String): T {
    if (!isSuccessful) throw ArrPaginationException(toApiError(failure))
    return body() ?: throw ArrPaginationException("$failure: empty response")
}

internal fun Response<*>.ensureSuccess(failure: String) {
    if (!isSuccessful) throw ArrPaginationException(toApiError(failure))
}

/** Offline rows stay on the error path so automations never report a stale refresh as successful. */
internal suspend fun <T, R> fetchLibrary(
    service: String,
    key: String,
    cache: LibraryCache<R>,
    forceRefresh: Boolean,
    type: Class<Array<T>>,
    request: suspend () -> Response<List<T>>,
    map: (T) -> R
): Resource<List<R>> {
    val revision = cache.snapshots.revision(key)
    if (!forceRefresh) cache.live.get(revision.memoryKey)?.let { return Resource.Success(it) }
    val response = try {
        request()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        if (!e.isConnectivityFailure()) throw e
        val memory = cache.live.get(revision.memoryKey)
        cache.live.invalidate(revision.memoryKey)
        val saved = memory ?: cache.snapshots.read(revision, type, map)
        val hint = if (saved.isNullOrEmpty()) "Check your network and try again." else "Showing the last saved library."
        return Resource.Error("$service is offline. $hint", saved, isOffline = true)
    }
    if (!response.isSuccessful) {
        val denied = response.code() == 401 || response.code() == 403
        if (denied) cache.invalidate(key) else cache.live.invalidate(revision.memoryKey)
        val message = if (denied) {
            "$service denied access (${response.code()}). Check the API key and permissions in Settings."
        } else response.toApiError("Failed to fetch $service library")
        return Resource.Error(message, isAccessDenied = denied)
    }
    val rows = response.body() ?: return Resource.Error("$service returned an empty response")
    val library = withContext(Dispatchers.Default) { rows.map(map) }
    cache.snapshots.save(revision, rows)
    cache.live.put(revision.memoryKey, library)
    return Resource.Success(library)
}
