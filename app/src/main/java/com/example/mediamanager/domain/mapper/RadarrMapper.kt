package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.dto.radarr.BackupDto
import com.example.mediamanager.data.remote.dto.radarr.HistoryRecordDto
import com.example.mediamanager.data.remote.dto.radarr.LogRecordDto
import com.example.mediamanager.data.remote.dto.radarr.MovieDto
import com.example.mediamanager.data.remote.dto.radarr.MovieFileDto
import com.example.mediamanager.data.remote.dto.radarr.MovieImageDto
import com.example.mediamanager.data.remote.dto.radarr.QualityProfileDto
import com.example.mediamanager.data.remote.dto.radarr.ReleaseDto
import com.example.mediamanager.data.remote.dto.radarr.RootFolderDto
import com.example.mediamanager.data.remote.dto.radarr.TagDto
import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieFile
import com.example.mediamanager.domain.model.MovieHistoryRecord
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.WantedItem
import java.util.Locale

fun MovieDto.toDomain(baseUrl: String): Movie {
    val posterImage = images?.find { it.coverType == "poster" }
    val fanartImage = images?.find { it.coverType == "fanart" }

    return Movie(
        id = id,
        title = title,
        originalTitle = originalTitle ?: title,
        status = status ?: "Unknown",
        overview = overview ?: "",
        year = year ?: 0,
        posterUrl = posterImage?.let { getImageUrl(it, baseUrl) },
        fanartUrl = fanartImage?.let { getImageUrl(it, baseUrl) },
        hasFile = hasFile ?: false,
        monitored = monitored ?: false,
        path = path ?: "",
        qualityProfileId = qualityProfileId ?: 0,
        tmdbId = tmdbId ?: 0,
        imdbId = imdbId,
        runtime = runtime ?: 0,
        sizeOnDisk = sizeOnDisk ?: 0L,
        studio = studio ?: "",
        genres = genres ?: emptyList(),
        digitalRelease = digitalRelease,
        physicalRelease = physicalRelease,
        inCinemas = inCinemas,
        movieFile = movieFile?.toDomain(),
        minimumAvailability = minimumAvailability ?: "released",
        rootFolderPath = rootFolderPath ?: "",
        tags = tags ?: emptyList(),
        added = added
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

private fun getImageUrl(image: MovieImageDto, baseUrl: String): String? {
    // Prefer remoteUrl (direct TMDB link) as it doesn't require authentication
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

fun MovieFileDto.toDomain(): MovieFile {
    val audioChannelsValue = mediaInfo?.audioChannels
    val audioChannelsFormatted = when {
        audioChannelsValue == null -> ""
        audioChannelsValue == audioChannelsValue.toLong().toDouble() -> audioChannelsValue.toLong().toString()
        else -> String.format(Locale.US, "%.1f", audioChannelsValue)
    }

    return MovieFile(
        id = id,
        relativePath = relativePath ?: "",
        path = path ?: "",
        size = size ?: 0L,
        dateAdded = dateAdded ?: "",
        qualityName = quality?.quality?.name ?: "",
        videoCodec = mediaInfo?.videoCodec ?: "",
        audioCodec = mediaInfo?.audioCodec ?: "",
        audioChannels = audioChannelsFormatted,
        resolution = mediaInfo?.resolution ?: "",
        releaseGroup = releaseGroup ?: "",
        audioLanguages = mediaInfo?.audioLanguages ?: "",
        subtitles = mediaInfo?.subtitles ?: "",
        qualityResolution = quality?.quality?.resolution ?: 0,
        runTime = mediaInfo?.runTime ?: ""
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

fun HistoryRecordDto.toDomain(): MovieHistoryRecord {
    return MovieHistoryRecord(
        id = id,
        sourceTitle = sourceTitle ?: "",
        quality = quality?.quality?.name ?: "",
        eventType = eventType ?: "",
        date = date ?: "",
        indexer = data?.indexer,
        releaseGroup = data?.releaseGroup
    )
}

fun MovieDto.toWantedItem(baseUrl: String): WantedItem.Movie {
    val posterImage = images?.find { it.coverType == "poster" }
    return WantedItem.Movie(
        id = id,
        movieTitle = title,
        year = year ?: 0,
        posterUrl = posterImage?.let { getImageUrl(it, baseUrl) },
        airDate = digitalRelease ?: physicalRelease ?: inCinemas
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
