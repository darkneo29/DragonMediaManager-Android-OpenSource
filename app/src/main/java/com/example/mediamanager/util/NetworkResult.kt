package com.example.mediamanager.util

import kotlinx.coroutines.CancellationException
import retrofit2.Response
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.io.IOException

/**
 * Builds a user-facing HTTP error while preserving the validation message returned by
 * Sonarr/Radarr. Their APIs frequently explain 400/409 responses in JSON, and reducing those
 * responses to a status code makes configuration and duplicate-path failures needlessly opaque.
 */
fun Response<*>.toApiError(prefix: String): String {
    val detail = runCatching { errorBody()?.string()?.trim().orEmpty() }
        .getOrDefault("")
        .takeIf { it.isNotBlank() }
        ?.let(::extractApiErrorDetail)
    return buildString {
        append(prefix)
        append(" (")
        append(code())
        append(")")
        if (!detail.isNullOrBlank()) {
            append(": ")
            append(detail.take(500))
        }
    }
}

private fun extractApiErrorDetail(body: String): String {
    return runCatching {
        val json = JsonParser.parseString(body)
        when {
            json.isJsonObject -> {
                val obj = json.asJsonObject
                sequenceOf("message", "error", "description", "detail")
                    .mapNotNull { key -> obj.get(key)?.asReadableText() }
                    .firstOrNull()
                    ?: obj.get("errors")?.asReadableText()
                    ?: body
            }
            else -> json.asReadableText() ?: body
        }
    }.getOrDefault(body)
}

private fun JsonElement.asReadableText(): String? = when {
    isJsonNull -> null
    isJsonPrimitive -> asString
    isJsonArray -> asJsonArray.mapNotNull { it.asReadableText() }.joinToString("; ")
    isJsonObject -> asJsonObject.entrySet().joinToString("; ") { (key, value) ->
        "$key: ${value.asReadableText().orEmpty()}"
    }
    else -> toString()
}

suspend fun <T> safeApiCall(
    apiCall: suspend () -> Response<T>
): Resource<T> {
    return try {
        val response = apiCall()
        if (response.isSuccessful) {
            response.body()?.let {
                Resource.Success(it)
            } ?: Resource.Error("Empty response body")
        } else {
            Resource.Error(response.toApiError("Request failed"))
        }
    } catch (e: IOException) {
        Resource.Error("Network error: ${e.localizedMessage ?: "Check your connection"}")
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Unexpected error: ${e.localizedMessage ?: "Unknown error"}")
    }
}
