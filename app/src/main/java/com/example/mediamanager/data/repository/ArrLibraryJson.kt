package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.EpisodeFile
import com.example.mediamanager.domain.model.MediaDownloadHistory
import com.example.mediamanager.domain.model.MediaFileIdentity
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject

/** JSON parsing shared by Radarr/Sonarr library file management. */
internal object ArrLibraryJson {

    fun history(json: JsonObject): MediaDownloadHistory? {
        val id = json.optInt("id") ?: return null
        val data = json.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()
            ?.associate { (key, value) -> key to value.optString() }
            .orEmpty()
        return MediaDownloadHistory(
            id = id,
            movieId = json.optInt("movieId"),
            seriesId = json.optInt("seriesId"),
            episodeId = json.optInt("episodeId"),
            eventType = json.get("eventType").optString().orEmpty(),
            sourceTitle = json.get("sourceTitle").optString().orEmpty(),
            downloadId = json.get("downloadId").optString(),
            data = data
        )
    }

    fun identity(json: JsonObject): MediaFileIdentity? {
        val id = json.optInt("id") ?: return null
        return MediaFileIdentity(id = id, movieId = json.optInt("movieId"), seriesId = json.optInt("seriesId"))
    }

    fun episodeFile(json: JsonObject): EpisodeFile? {
        val id = json.optInt("id") ?: return null
        val quality = json.obj("quality")?.obj("quality")
        val media = json.obj("mediaInfo")
        return EpisodeFile(
            id = id,
            seriesId = json.optInt("seriesId") ?: 0,
            seasonNumber = json.optInt("seasonNumber") ?: 0,
            relativePath = json.get("relativePath").optString().orEmpty(),
            path = json.get("path").optString().orEmpty(),
            size = json.get("size")?.takeUnless { it.isJsonNull }?.runCatching { asLong }?.getOrNull() ?: 0L,
            dateAdded = json.get("dateAdded").optString().orEmpty(),
            qualityName = quality?.get("name").optString().orEmpty(),
            qualityResolution = quality?.optInt("resolution") ?: 0,
            videoCodec = media?.get("videoCodec").optString().orEmpty(),
            audioCodec = media?.get("audioCodec").optString().orEmpty(),
            resolution = media?.get("resolution").optString().orEmpty(),
            releaseGroup = json.get("releaseGroup").optString().orEmpty(),
            runTime = media?.get("runTime").optString().orEmpty(),
            audioLanguages = media?.get("audioLanguages").optString().orEmpty(),
            subtitles = media?.get("subtitles").optString().orEmpty()
        )
    }

    /** Editor payload: `{ <idsKey>: [...], moveFiles: false, ...optional fields }`. */
    fun editorBody(idsKey: String, ids: List<Int>, fields: Map<String, Any?>): JsonObject = JsonObject().apply {
        add(idsKey, JsonArray().apply { ids.distinct().sorted().forEach { add(it) } })
        fields.forEach { (key, value) ->
            when (value) {
                null -> Unit
                is Boolean -> addProperty(key, value)
                is Number -> addProperty(key, value)
                is String -> addProperty(key, value)
                else -> addProperty(key, value.toString())
            }
        }
    }

    private fun JsonObject.obj(key: String): JsonObject? = get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.optInt(key: String): Int? = get(key)?.takeUnless { it.isJsonNull }?.let { element ->
        runCatching { element.asInt }.getOrNull()
    }

    private fun JsonElement?.optString(): String? = when {
        this == null || isJsonNull -> null
        isJsonPrimitive -> asString
        else -> toString()
    }
}
