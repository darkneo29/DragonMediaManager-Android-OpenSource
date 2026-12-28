package com.example.mediamanager.domain.model

/** A Sonarr episode file (`api/v3/episodefile`). */
data class EpisodeFile(
    val id: Int,
    val seriesId: Int,
    val seasonNumber: Int,
    val relativePath: String,
    val path: String,
    val size: Long,
    val dateAdded: String,
    val qualityName: String,
    val qualityResolution: Int = 0,
    val videoCodec: String = "",
    val audioCodec: String = "",
    val resolution: String = "",
    val releaseGroup: String = "",
    val runTime: String = "",
    val audioLanguages: String = "",
    val subtitles: String = ""
) {
    val fileName: String
        get() = fileNameOf(relativePath, path, id)
}

/** File name shown in file cards and confirmations. */
val MovieFile.fileName: String
    get() = fileNameOf(relativePath, path, id)

private fun fileNameOf(relativePath: String, path: String, id: Int): String =
    relativePath.substringAfterLast('/').ifBlank { path.substringAfterLast('/') }.ifBlank { "File $id" }

/** Owner of a movie/episode file as reported by the server immediately before deletion. */
data class MediaFileIdentity(
    val id: Int,
    val movieId: Int?,
    val seriesId: Int?
)

/** A raw Radarr/Sonarr history record, keeping the download ID and data map used for exact matching. */
data class MediaDownloadHistory(
    val id: Int,
    val movieId: Int? = null,
    val seriesId: Int? = null,
    val episodeId: Int? = null,
    val eventType: String,
    val sourceTitle: String,
    val downloadId: String? = null,
    val data: Map<String, String?> = emptyMap()
)

/** "S01E02" style code. */
val Episode.episodeCode: String
    get() = "S%02dE%02d".format(seasonNumber, episodeNumber)

/** "S01E02 - Title" style display title. */
val Episode.displayTitle: String
    get() = if (title.isBlank()) episodeCode else "$episodeCode - $title"
