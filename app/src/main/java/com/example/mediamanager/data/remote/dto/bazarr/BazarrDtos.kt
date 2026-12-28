package com.example.mediamanager.data.remote.dto.bazarr

import com.google.gson.annotations.SerializedName

data class BazarrSystemStatusResponseDto(
    @SerializedName("data") val data: BazarrSystemStatusDto?
)

data class BazarrSystemStatusDto(
    @SerializedName("bazarr_version") val bazarrVersion: String?,
    @SerializedName("package_version") val packageVersion: String?
)

data class BazarrLanguageDto(
    @SerializedName("name") val name: String?,
    @SerializedName("code2") val code2: String?,
    @SerializedName("code3") val code3: String?,
    @SerializedName("forced") val forced: Boolean?,
    @SerializedName("hi") val hi: Boolean?,
    @SerializedName("path") val path: String?,
    @SerializedName("file_size") val fileSize: Long?
)

data class BazarrWantedMoviesResponseDto(
    @SerializedName("data") val data: List<BazarrWantedMovieDto>?,
    @SerializedName("total") val total: Int?
)

data class BazarrWantedMovieDto(
    @SerializedName("title") val title: String?,
    @SerializedName("missing_subtitles") val missingSubtitles: List<BazarrLanguageDto>?,
    @SerializedName("radarrId") val radarrId: Int?,
    @SerializedName("sceneName") val sceneName: String?,
    @SerializedName("tags") val tags: List<String>?
)

data class BazarrWantedEpisodesResponseDto(
    @SerializedName("data") val data: List<BazarrWantedEpisodeDto>?,
    @SerializedName("total") val total: Int?
)

data class BazarrWantedEpisodeDto(
    @SerializedName("seriesTitle") val seriesTitle: String?,
    @SerializedName("episode_number") val episodeNumber: String?,
    @SerializedName("episodeTitle") val episodeTitle: String?,
    @SerializedName("missing_subtitles") val missingSubtitles: List<BazarrLanguageDto>?,
    @SerializedName("sonarrSeriesId") val sonarrSeriesId: Int?,
    @SerializedName("sonarrEpisodeId") val sonarrEpisodeId: Int?,
    @SerializedName("sceneName") val sceneName: String?,
    @SerializedName("tags") val tags: List<String>?,
    @SerializedName("seriesType") val seriesType: String?
)

data class BazarrMoviesResponseDto(
    @SerializedName("data") val data: List<BazarrMovieDto>?,
    @SerializedName("total") val total: Int?
)

data class BazarrMovieDto(
    @SerializedName("title") val title: String?,
    @SerializedName("radarrId") val radarrId: Int?,
    @SerializedName("subtitles") val subtitles: List<BazarrLanguageDto>?,
    @SerializedName("missing_subtitles") val missingSubtitles: List<BazarrLanguageDto>?
)

data class BazarrEpisodesResponseDto(
    @SerializedName("data") val data: List<BazarrEpisodeDto>?
)

data class BazarrEpisodeDto(
    @SerializedName("title") val title: String?,
    @SerializedName("sonarrEpisodeId") val sonarrEpisodeId: Int?,
    @SerializedName("sonarrSeriesId") val sonarrSeriesId: Int?,
    @SerializedName("season") val season: Int?,
    @SerializedName("episode") val episode: Int?,
    @SerializedName("subtitles") val subtitles: List<BazarrLanguageDto>?,
    @SerializedName("missing_subtitles") val missingSubtitles: List<BazarrLanguageDto>?
)

data class BazarrBadgesDto(
    @SerializedName("episodes") val episodes: Int?,
    @SerializedName("movies") val movies: Int?
)
