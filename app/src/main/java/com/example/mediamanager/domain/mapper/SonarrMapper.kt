package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.sonarr.BackupDto
import com.example.mediamanager.data.remote.dto.sonarr.CommandResponseDto
import com.example.mediamanager.data.remote.dto.sonarr.EpisodeDto
import com.example.mediamanager.data.remote.dto.sonarr.ImageDto
import com.example.mediamanager.data.remote.dto.sonarr.LogRecordDto
import com.example.mediamanager.data.remote.dto.sonarr.QualityProfileDto
import com.example.mediamanager.data.remote.dto.sonarr.ReleaseDto
import com.example.mediamanager.data.remote.dto.sonarr.RootFolderDto
import com.example.mediamanager.data.remote.dto.sonarr.SeriesDto
import com.example.mediamanager.data.remote.dto.sonarr.TagDto
import com.example.mediamanager.data.remote.dto.sonarr.WantedEpisodeDto
import com.example.mediamanager.domain.model.CommandResult
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Season
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.SonarrCalendarEpisode
import com.example.mediamanager.domain.model.WantedItem

fun SeriesDto.toDomain(baseUrl: String): Series {
    val posterImage = images?.find { it.coverType == "poster" }
    val bannerImage = images?.find { it.coverType == "banner" }
    val fanartImage = images?.find { it.coverType == "fanart" }

    return Series(
        id = id,
        title = title,
        status = status ?: "Unknown",
        overview = overview ?: "",
        network = network ?: "",
        year = year ?: 0,
        posterUrl = posterImage?.let { getImageUrl(it, baseUrl) },
        bannerUrl = bannerImage?.let { getImageUrl(it, baseUrl) },
        seasons = seasons?.map { season ->
            Season(
                seasonNumber = season.seasonNumber,
                monitored = season.monitored ?: false,
                episodeCount = season.statistics?.episodeCount ?: 0,
                episodeFileCount = season.statistics?.episodeFileCount ?: 0,
                percentComplete = season.statistics?.percentOfEpisodes ?: 0.0
            )
        } ?: emptyList(),
        monitored = monitored ?: false,
        path = path ?: "",
        qualityProfileId = qualityProfileId ?: 0,
        tvdbId = tvdbId ?: 0,
        episodeCount = statistics?.episodeCount ?: 0,
        episodeFileCount = statistics?.episodeFileCount ?: 0,
        sizeOnDisk = statistics?.sizeOnDisk ?: 0L,
        nextAiring = nextAiring,
        firstAired = firstAired,
        rootFolderPath = rootFolderPath ?: "",
        seriesType = seriesType ?: "standard",
        seasonFolder = seasonFolder ?: true,
        monitorNewItems = monitorNewItems ?: "all",
        tags = tags ?: emptyList(),
        added = added,
        fanartUrl = fanartImage?.let { getImageUrl(it, baseUrl) }
    )
}

fun TagDto.toDomain(): MediaTag = MediaTag(id = id, label = label)

fun QualityProfileDto.toDomain(): QualityProfile {
    return QualityProfile(
        id = id,
        name = name
    )
}

fun RootFolderDto.toDomain(): RootFolder {
    return RootFolder(
        id = id,
        path = path,
        freeSpace = freeSpace ?: 0L
    )
}

private fun getImageUrl(image: ImageDto, baseUrl: String): String? {
    // Prefer remoteUrl (direct TVDB link) as it doesn't require authentication
    if (!image.remoteUrl.isNullOrBlank()) {
        return image.remoteUrl
    }
    // Fallback to local URL. API auth headers are injected by the app's Coil ImageLoader.
    if (!image.url.isNullOrBlank()) {
        if (image.url.startsWith("http://") || image.url.startsWith("https://")) {
            return image.url
        }
        val cleanBase = baseUrl.trimEnd('/')
        val cleanRelative = image.url.trimStart('/')
        return "$cleanBase/$cleanRelative"
    }
    return null
}

fun EpisodeDto.toDomain(): Episode {
    return Episode(
        id = id,
        seriesId = seriesId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title ?: "Episode $episodeNumber",
        airDate = airDate,
        overview = overview ?: "",
        hasFile = hasFile ?: false,
        monitored = monitored ?: false,
        grabbed = grabbed ?: false,
        episodeFileId = episodeFileId,
        airDateUtc = airDateUtc
    )
}

fun EpisodeDto.toCalendarDomain(baseUrl: String): SonarrCalendarEpisode {
    val poster = series?.images?.firstOrNull { it.coverType == "poster" }
    return SonarrCalendarEpisode(
        id = id,
        seriesId = seriesId,
        seriesTitle = series?.title ?: "Unknown Series",
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        episodeTitle = title ?: "Episode $episodeNumber",
        airDate = airDateUtc ?: airDate,
        posterUrl = poster?.let { getImageUrl(it, baseUrl) }
    )
}

fun CommandResponseDto.toDomain(): CommandResult {
    return CommandResult(
        id = id,
        name = commandName ?: name ?: "Unknown",
        status = status ?: "unknown",
        message = message
    )
}

fun ReleaseDto.toDomain(): MovieRelease {
    return MovieRelease(
        guid = guid,
        quality = quality?.quality?.name ?: "Unknown",
        title = title ?: "",
        size = size ?: 0L,
        age = age ?: 0,
        indexer = indexer ?: "",
        indexerId = indexerId ?: 0,
        seeders = seeders,
        leechers = leechers,
        protocol = protocol ?: "",
        rejected = rejected ?: false,
        rejections = rejections ?: emptyList(),
        customFormatScore = customFormatScore ?: 0,
        releaseGroup = releaseGroup ?: ""
    )
}

fun WantedEpisodeDto.toDomain(baseUrl: String): WantedItem.Episode {
    val posterImage = series?.images?.find { it.coverType == "poster" }
    return WantedItem.Episode(
        id = id,
        seriesId = seriesId,
        seriesTitle = series?.title ?: "Unknown Series",
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        episodeTitle = title ?: "Episode $episodeNumber",
        posterUrl = posterImage?.let { getImageUrl(it, baseUrl) },
        airDate = airDate
    )
}

fun LogRecordDto.toDomain(): LogRecord {
    return LogRecord(
        id = id,
        time = time ?: "",
        level = level ?: "Unknown",
        logger = logger ?: "",
        message = message ?: "",
        exception = exception
    )
}

fun BackupDto.toDomain(): ServiceBackup {
    return ServiceBackup(
        id = id,
        name = name ?: "",
        path = path ?: "",
        type = type ?: "",
        time = time ?: ""
    )
}
