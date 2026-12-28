package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.bazarr.BazarrEpisodeDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrLanguageDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrMovieDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrWantedEpisodeDto
import com.example.mediamanager.data.remote.dto.bazarr.BazarrWantedMovieDto
import com.example.mediamanager.domain.model.BazarrEpisodeSubtitleState
import com.example.mediamanager.domain.model.BazarrMovieSubtitleState
import com.example.mediamanager.domain.model.BazarrSubtitleLanguage
import com.example.mediamanager.domain.model.BazarrWantedItem

fun BazarrLanguageDto.toDomain(): BazarrSubtitleLanguage {
    return BazarrSubtitleLanguage(
        name = name ?: "Unknown",
        code2 = code2 ?: "",
        code3 = code3 ?: "",
        forced = forced ?: false,
        hi = hi ?: false,
        path = path,
        fileSize = fileSize
    )
}

fun BazarrWantedMovieDto.toDomain(): BazarrWantedItem.Movie? {
    val id = radarrId ?: return null
    return BazarrWantedItem.Movie(
        radarrId = id,
        title = title ?: "Unknown Movie",
        sceneName = sceneName ?: "",
        tags = tags ?: emptyList(),
        missingSubtitles = missingSubtitles?.map { it.toDomain() } ?: emptyList()
    )
}

fun BazarrWantedEpisodeDto.toDomain(): BazarrWantedItem.Episode? {
    val seriesId = sonarrSeriesId ?: return null
    val episodeId = sonarrEpisodeId ?: return null
    return BazarrWantedItem.Episode(
        sonarrSeriesId = seriesId,
        sonarrEpisodeId = episodeId,
        seriesTitle = seriesTitle ?: "Unknown Series",
        episodeNumber = episodeNumber ?: "",
        episodeTitle = episodeTitle ?: "Unknown Episode",
        sceneName = sceneName ?: "",
        tags = tags ?: emptyList(),
        seriesType = seriesType ?: "",
        missingSubtitles = missingSubtitles?.map { it.toDomain() } ?: emptyList()
    )
}

fun BazarrMovieDto.toDomain(): BazarrMovieSubtitleState? {
    val id = radarrId ?: return null
    return BazarrMovieSubtitleState(
        radarrId = id,
        title = title ?: "Unknown Movie",
        subtitles = subtitles?.map { it.toDomain() } ?: emptyList(),
        missingSubtitles = missingSubtitles?.map { it.toDomain() } ?: emptyList()
    )
}

fun BazarrEpisodeDto.toDomain(): BazarrEpisodeSubtitleState? {
    val episodeId = sonarrEpisodeId ?: return null
    val seriesId = sonarrSeriesId ?: return null
    return BazarrEpisodeSubtitleState(
        sonarrEpisodeId = episodeId,
        sonarrSeriesId = seriesId,
        title = title ?: "Unknown Episode",
        season = season ?: 0,
        episode = episode ?: 0,
        subtitles = subtitles?.map { it.toDomain() } ?: emptyList(),
        missingSubtitles = missingSubtitles?.map { it.toDomain() } ?: emptyList()
    )
}
