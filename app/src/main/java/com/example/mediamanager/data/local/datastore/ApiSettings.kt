package com.example.mediamanager.data.local.datastore

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonSyntaxException
import com.google.gson.JsonParser

data class ApiSettings(
    val sonarrUrl: String = "",
    val sonarrApiKey: String = "",
    val radarrUrl: String = "",
    val radarrApiKey: String = "",
    val bazarrUrl: String = "",
    val bazarrApiKey: String = "",
    val sabnzbdUrl: String = "",
    val sabnzbdApiKey: String = "",
    val tmdbToken: String = "",
    val unraidUrl: String = "",
    val unraidApiKey: String = "",
    val alertsEnabled: Boolean = false,
    // Persisted connection status (true = connected, false = failed, null = untested)
    val sonarrConnected: Boolean? = null,
    val radarrConnected: Boolean? = null,
    val bazarrConnected: Boolean? = null,
    val sabnzbdConnected: Boolean? = null,
    val tmdbConnected: Boolean? = null,
    val unraidConnected: Boolean? = null,
    val sonarrInstances: List<ServiceInstance> = emptyList(),
    val radarrInstances: List<ServiceInstance> = emptyList(),
    val activeSonarrInstanceId: String = "",
    val activeRadarrInstanceId: String = "",
    val movieAddDefaults: MovieAddDefaults = MovieAddDefaults(),
    val seriesAddDefaults: SeriesAddDefaults = SeriesAddDefaults()
) {
    val isSonarrConfigured: Boolean
        get() = sonarrUrl.isNotBlank() && sonarrApiKey.isNotBlank()

    val isRadarrConfigured: Boolean
        get() = radarrUrl.isNotBlank() && radarrApiKey.isNotBlank()

    val isBazarrConfigured: Boolean
        get() = bazarrUrl.isNotBlank() && bazarrApiKey.isNotBlank()

    val isSabnzbdConfigured: Boolean
        get() = sabnzbdUrl.isNotBlank() && sabnzbdApiKey.isNotBlank()

    val isTmdbConfigured: Boolean
        get() = tmdbToken.isNotBlank()

    val isUnraidConfigured: Boolean
        get() = unraidUrl.isNotBlank() && unraidApiKey.isNotBlank()

    fun toJson(): String = sharedGson.toJson(this)

    companion object {
        private val sharedGson = Gson()

        fun fromJson(json: String): ApiSettings? {
            return try {
                val parsed = JsonParser.parseString(json)
                if (!parsed.isJsonObject) return null
                val obj = parsed.asJsonObject
                ApiSettings(
                    sonarrUrl = obj.stringOrDefault("sonarrUrl"),
                    sonarrApiKey = obj.stringOrDefault("sonarrApiKey"),
                    radarrUrl = obj.stringOrDefault("radarrUrl"),
                    radarrApiKey = obj.stringOrDefault("radarrApiKey"),
                    bazarrUrl = obj.stringOrDefault("bazarrUrl"),
                    bazarrApiKey = obj.stringOrDefault("bazarrApiKey"),
                    sabnzbdUrl = obj.stringOrDefault("sabnzbdUrl"),
                    sabnzbdApiKey = obj.stringOrDefault("sabnzbdApiKey"),
                    tmdbToken = obj.stringOrDefault("tmdbToken"),
                    unraidUrl = obj.stringOrDefault("unraidUrl"),
                    unraidApiKey = obj.stringOrDefault("unraidApiKey"),
                    alertsEnabled = obj.boolOrDefault("alertsEnabled", false),
                    sonarrConnected = obj.boolOrNull("sonarrConnected"),
                    radarrConnected = obj.boolOrNull("radarrConnected"),
                    bazarrConnected = obj.boolOrNull("bazarrConnected"),
                    sabnzbdConnected = obj.boolOrNull("sabnzbdConnected"),
                    tmdbConnected = obj.boolOrNull("tmdbConnected"),
                    unraidConnected = obj.boolOrNull("unraidConnected"),
                    sonarrInstances = obj.serviceInstances("sonarrInstances"),
                    radarrInstances = obj.serviceInstances("radarrInstances"),
                    activeSonarrInstanceId = obj.stringOrDefault("activeSonarrInstanceId"),
                    activeRadarrInstanceId = obj.stringOrDefault("activeRadarrInstanceId"),
                    movieAddDefaults = obj.objectOrNull("movieAddDefaults")?.toMovieAddDefaults()
                        ?: MovieAddDefaults(),
                    seriesAddDefaults = obj.objectOrNull("seriesAddDefaults")?.toSeriesAddDefaults()
                        ?: SeriesAddDefaults()
                )
            } catch (_: IllegalStateException) {
                null
            } catch (_: NumberFormatException) {
                null
            } catch (_: JsonSyntaxException) {
                null
            } catch (_: ClassCastException) {
                null
            } catch (_: UnsupportedOperationException) {
                null
            }
        }

        private fun JsonObject.stringOrDefault(key: String, default: String = ""): String {
            val value = get(key) ?: return default
            return if (value.isJsonPrimitive) value.asString else default
        }

        private fun JsonObject.boolOrNull(key: String): Boolean? {
            val value = get(key) ?: return null
            return if (value.isJsonPrimitive) value.asBoolean else null
        }

        private fun JsonObject.boolOrDefault(key: String, default: Boolean): Boolean {
            val value = get(key) ?: return default
            return if (value.isJsonPrimitive) value.asBoolean else default
        }

        private fun JsonObject.intOrNull(key: String): Int? {
            val value = get(key) ?: return null
            if (value.isJsonNull) return null
            if (!value.isJsonPrimitive) throw IllegalStateException("Expected primitive int for $key")
            return value.asInt
        }

        private fun JsonObject.objectOrNull(key: String): JsonObject? {
            val value = get(key) ?: return null
            return if (value.isJsonNull || !value.isJsonObject) null else value.asJsonObject
        }

        private fun JsonObject.intList(key: String): List<Int> {
            val value = get(key) ?: return emptyList()
            if (!value.isJsonArray) return emptyList()
            return value.asJsonArray.mapNotNull { element ->
                if (element.isJsonPrimitive) runCatching { element.asInt }.getOrNull() else null
            }
        }

        private fun JsonObject.serviceInstances(key: String): List<ServiceInstance> {
            val array = get(key)?.takeIf { it.isJsonArray }?.asJsonArray ?: return emptyList()
            return array.mapNotNull { value ->
                value.takeIf { it.isJsonObject }?.asJsonObject?.let { item ->
                    val id = item.stringOrDefault("id")
                    if (id.isBlank()) null else ServiceInstance(
                        id = id,
                        name = item.stringOrDefault("name", "Server"),
                        url = item.stringOrDefault("url"),
                        apiKey = item.stringOrDefault("apiKey")
                    )
                }
            }
        }

        private fun JsonObject.toMovieAddDefaults(): MovieAddDefaults {
            return MovieAddDefaults(
                qualityProfileId = intOrNull("qualityProfileId"),
                rootFolderPath = stringOrDefault("rootFolderPath"),
                monitorMode = stringOrDefault("monitorMode", MovieAddDefaults().monitorMode),
                minimumAvailability = stringOrDefault(
                    "minimumAvailability",
                    MovieAddDefaults().minimumAvailability
                ),
                searchForMovie = boolOrDefault("searchForMovie", MovieAddDefaults().searchForMovie),
                tagIds = intList("tagIds")
            )
        }

        private fun JsonObject.toSeriesAddDefaults(): SeriesAddDefaults {
            return SeriesAddDefaults(
                qualityProfileId = intOrNull("qualityProfileId"),
                rootFolderPath = stringOrDefault("rootFolderPath"),
                monitorMode = stringOrDefault("monitorMode", SeriesAddDefaults().monitorMode),
                searchForMissingEpisodes = boolOrDefault(
                    "searchForMissingEpisodes",
                    SeriesAddDefaults().searchForMissingEpisodes
                ),
                searchForCutoffUnmetEpisodes = boolOrDefault(
                    "searchForCutoffUnmetEpisodes",
                    SeriesAddDefaults().searchForCutoffUnmetEpisodes
                ),
                seriesType = stringOrDefault("seriesType", SeriesAddDefaults().seriesType),
                seasonFolder = boolOrDefault("seasonFolder", SeriesAddDefaults().seasonFolder),
                monitorNewItems = stringOrDefault(
                    "monitorNewItems",
                    SeriesAddDefaults().monitorNewItems
                ),
                monitored = boolOrDefault("monitored", SeriesAddDefaults().monitored),
                tagIds = intList("tagIds")
            )
        }
    }
}

data class ServiceInstance(
    val id: String,
    val name: String,
    val url: String,
    val apiKey: String
)

data class MovieAddDefaults(
    val qualityProfileId: Int? = null,
    val rootFolderPath: String = "",
    val monitorMode: String = "movieOnly",
    val minimumAvailability: String = "released",
    val searchForMovie: Boolean = true,
    /** Radarr tag IDs applied when adding (shared by the add screen, Discover, Wear and Android Auto). */
    val tagIds: List<Int> = emptyList()
)

data class SeriesAddDefaults(
    val qualityProfileId: Int? = null,
    val rootFolderPath: String = "",
    val monitorMode: String = "all",
    val searchForMissingEpisodes: Boolean = true,
    val searchForCutoffUnmetEpisodes: Boolean = false,
    val seriesType: String = "standard",
    val seasonFolder: Boolean = true,
    val monitorNewItems: String = "all",
    /** Whether the series itself is monitored after adding. */
    val monitored: Boolean = true,
    /** Sonarr tag IDs applied when adding. */
    val tagIds: List<Int> = emptyList()
)
