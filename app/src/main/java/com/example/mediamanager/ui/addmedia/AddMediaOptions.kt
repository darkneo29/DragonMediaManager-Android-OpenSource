package com.example.mediamanager.ui.addmedia

import com.example.mediamanager.data.local.datastore.MovieAddDefaults
import com.example.mediamanager.data.local.datastore.SeriesAddDefaults
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder

/** One selectable option: the API value and the label shown to the user. */
data class AddOptionChoice(val value: String, val label: String)

/** Add behaviour presets shared by the add screens, Quick Add and Add Defaults (iOS `AddBehaviorPreset`). */
enum class AddBehaviorPreset(val title: String) {
    DOWNLOAD_NOW("Download Now"),
    MONITOR_ONLY("Monitor Only"),
    ADD_ONLY("Add Only")
}

object AddOptionChoices {
    val minimumAvailability = listOf(
        AddOptionChoice("announced", "Announced"),
        AddOptionChoice("inCinemas", "In Cinemas"),
        AddOptionChoice("released", "Released")
    )

    val movieMonitor = listOf(
        AddOptionChoice("movieOnly", "Movie Only"),
        AddOptionChoice("movieAndCollection", "Movie & Collection"),
        AddOptionChoice("none", "None")
    )

    val seriesMonitor = listOf(
        AddOptionChoice("all", "All Seasons"),
        AddOptionChoice("future", "Future Episodes"),
        AddOptionChoice("missing", "Missing Episodes"),
        AddOptionChoice("existing", "Existing Episodes"),
        AddOptionChoice("firstSeason", "First Season Only"),
        AddOptionChoice("lastSeason", "Latest Season"),
        AddOptionChoice("pilot", "Pilot Only"),
        AddOptionChoice("recent", "Recent Episodes"),
        AddOptionChoice("monitorSpecials", "Monitor Specials"),
        AddOptionChoice("unmonitorSpecials", "Skip Specials"),
        AddOptionChoice("none", "None")
    )

    val seriesType = listOf(
        AddOptionChoice("standard", "Standard"),
        AddOptionChoice("daily", "Daily"),
        AddOptionChoice("anime", "Anime")
    )

    val newEpisodes = listOf(
        AddOptionChoice("all", "Monitor New Episodes"),
        AddOptionChoice("none", "Ignore New Episodes")
    )

    fun label(choices: List<AddOptionChoice>, value: String): String =
        choices.firstOrNull { it.value == value }?.label ?: value

    fun coerce(choices: List<AddOptionChoice>, value: String, fallback: String): String =
        if (choices.any { it.value == value }) value else fallback
}

/** Last path component of a root folder, e.g. "/data/movies/" -> "movies" (iOS `folderName`). */
fun RootFolder.folderName(): String = path.folderName()

fun String.folderName(): String =
    trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifBlank { this }

/** "None", "a, b" or "N Tags" (iOS `tagSummary`). */
fun tagSummary(selectedTagIds: Set<Int>, tags: List<MediaTag>): String {
    val labels = tags.filter { it.id in selectedTagIds }.map { it.label }
    return when {
        labels.isEmpty() -> "None"
        labels.size <= 2 -> labels.joinToString(", ")
        else -> "${labels.size} Tags"
    }
}

private fun resolveProfileId(preferred: Int?, profiles: List<QualityProfile>): Int? =
    profiles.firstOrNull { it.id == preferred }?.id ?: profiles.firstOrNull()?.id ?: preferred

private fun resolveFolderPath(preferred: String, folders: List<RootFolder>): String =
    folders.firstOrNull { it.path == preferred }?.path ?: folders.firstOrNull()?.path ?: preferred

private fun resolveTags(preferred: Collection<Int>, tags: List<MediaTag>?): Set<Int> =
    // When tags could not be loaded keep the saved selection rather than silently dropping it.
    if (tags == null) preferred.toSet() else preferred.filter { id -> tags.any { it.id == id } }.toSet()

private fun summary(profileName: String?, folderPath: String, behavior: String): String {
    val folder = folderPath.takeIf { it.isNotBlank() }?.folderName() ?: "Folder"
    return "${profileName ?: "Profile"} · $folder · $behavior"
}

/** Editable Radarr add options. */
data class MovieAddOptions(
    val qualityProfileId: Int? = null,
    val rootFolderPath: String = "",
    val minimumAvailability: String = "released",
    val monitorMode: String = "movieOnly",
    val searchForMovie: Boolean = true,
    val tagIds: Set<Int> = emptySet()
) {
    val monitored: Boolean get() = monitorMode != "none"

    fun applyPreset(preset: AddBehaviorPreset): MovieAddOptions = when (preset) {
        AddBehaviorPreset.DOWNLOAD_NOW -> copy(monitorMode = "movieOnly", searchForMovie = true)
        AddBehaviorPreset.MONITOR_ONLY -> copy(monitorMode = "movieOnly", searchForMovie = false)
        AddBehaviorPreset.ADD_ONLY -> copy(monitorMode = "none", searchForMovie = false)
    }

    /** One-line summary, e.g. "HD-1080p · movies · Search now". */
    fun summary(profiles: List<QualityProfile>): String = summary(
        profileName = profiles.firstOrNull { it.id == qualityProfileId }?.name,
        folderPath = rootFolderPath,
        behavior = if (searchForMovie) "Search now" else AddOptionChoices.label(AddOptionChoices.movieMonitor, monitorMode)
    )

    fun toDefaults(): MovieAddDefaults = MovieAddDefaults(
        qualityProfileId = qualityProfileId,
        rootFolderPath = rootFolderPath,
        monitorMode = monitorMode,
        minimumAvailability = minimumAvailability,
        searchForMovie = searchForMovie,
        tagIds = tagIds.sorted()
    )

    companion object {
        /** Saved defaults resolved against what the server currently offers. */
        fun fromDefaults(
            defaults: MovieAddDefaults,
            profiles: List<QualityProfile> = emptyList(),
            folders: List<RootFolder> = emptyList(),
            tags: List<MediaTag>? = null
        ): MovieAddOptions = MovieAddOptions(
            qualityProfileId = resolveProfileId(defaults.qualityProfileId, profiles),
            rootFolderPath = resolveFolderPath(defaults.rootFolderPath, folders),
            minimumAvailability = AddOptionChoices.coerce(
                AddOptionChoices.minimumAvailability, defaults.minimumAvailability, "released"
            ),
            monitorMode = AddOptionChoices.coerce(AddOptionChoices.movieMonitor, defaults.monitorMode, "movieOnly"),
            searchForMovie = defaults.searchForMovie,
            tagIds = resolveTags(defaults.tagIds, tags)
        )
    }
}

/** Editable Sonarr add options. */
data class SeriesAddOptions(
    val qualityProfileId: Int? = null,
    val rootFolderPath: String = "",
    val seriesType: String = "standard",
    val monitorMode: String = "all",
    val monitorNewItems: String = "all",
    val monitored: Boolean = true,
    val seasonFolder: Boolean = true,
    val searchForMissingEpisodes: Boolean = true,
    val searchForCutoffUnmetEpisodes: Boolean = false,
    val tagIds: Set<Int> = emptySet()
) {
    fun applyPreset(preset: AddBehaviorPreset): SeriesAddOptions = when (preset) {
        AddBehaviorPreset.DOWNLOAD_NOW -> copy(
            monitored = true,
            monitorMode = "all",
            searchForMissingEpisodes = true
        )
        AddBehaviorPreset.MONITOR_ONLY -> copy(
            monitored = true,
            monitorMode = "all",
            searchForMissingEpisodes = false,
            searchForCutoffUnmetEpisodes = false
        )
        AddBehaviorPreset.ADD_ONLY -> copy(
            monitored = false,
            monitorMode = "none",
            searchForMissingEpisodes = false,
            searchForCutoffUnmetEpisodes = false
        )
    }

    /** TV-only "Future Episodes" preset. */
    fun applyFutureEpisodesPreset(): SeriesAddOptions = copy(
        monitored = true,
        monitorMode = "future",
        searchForMissingEpisodes = false,
        searchForCutoffUnmetEpisodes = false
    )

    fun summary(profiles: List<QualityProfile>): String = summary(
        profileName = profiles.firstOrNull { it.id == qualityProfileId }?.name,
        folderPath = rootFolderPath,
        behavior = if (searchForMissingEpisodes) {
            "Search now"
        } else {
            AddOptionChoices.label(AddOptionChoices.seriesMonitor, monitorMode)
        }
    )

    fun toDefaults(): SeriesAddDefaults = SeriesAddDefaults(
        qualityProfileId = qualityProfileId,
        rootFolderPath = rootFolderPath,
        monitorMode = monitorMode,
        searchForMissingEpisodes = searchForMissingEpisodes,
        searchForCutoffUnmetEpisodes = searchForCutoffUnmetEpisodes,
        seriesType = seriesType,
        seasonFolder = seasonFolder,
        monitorNewItems = monitorNewItems,
        monitored = monitored,
        tagIds = tagIds.sorted()
    )

    companion object {
        fun fromDefaults(
            defaults: SeriesAddDefaults,
            profiles: List<QualityProfile> = emptyList(),
            folders: List<RootFolder> = emptyList(),
            tags: List<MediaTag>? = null
        ): SeriesAddOptions = SeriesAddOptions(
            qualityProfileId = resolveProfileId(defaults.qualityProfileId, profiles),
            rootFolderPath = resolveFolderPath(defaults.rootFolderPath, folders),
            seriesType = AddOptionChoices.coerce(AddOptionChoices.seriesType, defaults.seriesType, "standard"),
            monitorMode = AddOptionChoices.coerce(AddOptionChoices.seriesMonitor, defaults.monitorMode, "all"),
            monitorNewItems = AddOptionChoices.coerce(AddOptionChoices.newEpisodes, defaults.monitorNewItems, "all"),
            monitored = defaults.monitored,
            seasonFolder = defaults.seasonFolder,
            searchForMissingEpisodes = defaults.searchForMissingEpisodes,
            searchForCutoffUnmetEpisodes = defaults.searchForCutoffUnmetEpisodes,
            tagIds = resolveTags(defaults.tagIds, tags)
        )
    }
}
