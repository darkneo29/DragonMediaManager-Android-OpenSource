package com.example.mediamanager.domain.mapper

import com.example.mediamanager.data.remote.api.TmdbApiService
import com.example.mediamanager.data.remote.dto.TmdbMovieDetailsDto
import com.example.mediamanager.data.remote.dto.TmdbMovieDto
import com.example.mediamanager.data.remote.dto.TmdbTVShowDetailsDto
import com.example.mediamanager.data.remote.dto.TmdbTVShowDto
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbMovieDetails
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.domain.model.TmdbTVShowDetails

/**
 * Mapper for converting TMDB DTOs to domain models.
 */
object TmdbMapper {

    fun TmdbMovieDto.toDomain(): TmdbMovie {
        val year = releaseDate?.take(4)?.toIntOrNull()
        return TmdbMovie(
            id = id,
            title = title,
            overview = overview,
            posterUrl = TmdbApiService.getPosterUrl(posterPath),
            backdropUrl = TmdbApiService.getBackdropUrl(backdropPath),
            releaseDate = releaseDate,
            year = year,
            voteAverage = voteAverage,
            isInLibrary = false
        )
    }

    fun TmdbTVShowDto.toDomain(): TmdbTVShow {
        val year = firstAirDate?.take(4)?.toIntOrNull()
        return TmdbTVShow(
            id = id,
            name = name,
            overview = overview,
            posterUrl = TmdbApiService.getPosterUrl(posterPath),
            backdropUrl = TmdbApiService.getBackdropUrl(backdropPath),
            firstAirDate = firstAirDate,
            year = year,
            voteAverage = voteAverage,
            isInLibrary = false
        )
    }

    fun List<TmdbMovieDto>.toMovieDomainList(): List<TmdbMovie> {
        return map { it.toDomain() }
    }

    fun List<TmdbTVShowDto>.toTVShowDomainList(): List<TmdbTVShow> {
        return map { it.toDomain() }
    }

    fun TmdbMovieDetailsDto.toDomain(): TmdbMovieDetails {
        val year = releaseDate?.take(4)?.toIntOrNull()
        return TmdbMovieDetails(
            id = id,
            title = title,
            overview = overview,
            posterUrl = TmdbApiService.getPosterUrl(posterPath, TmdbApiService.POSTER_SIZE_W500),
            backdropUrl = TmdbApiService.getBackdropUrl(backdropPath),
            releaseDate = releaseDate,
            year = year,
            runtime = runtime,
            voteAverage = voteAverage,
            genres = genres?.map { it.name } ?: emptyList(),
            status = status,
            tagline = tagline
        )
    }

    fun TmdbTVShowDetailsDto.toDomain(): TmdbTVShowDetails {
        val year = firstAirDate?.take(4)?.toIntOrNull()
        return TmdbTVShowDetails(
            id = id,
            name = name,
            overview = overview,
            posterUrl = TmdbApiService.getPosterUrl(posterPath, TmdbApiService.POSTER_SIZE_W500),
            backdropUrl = TmdbApiService.getBackdropUrl(backdropPath),
            firstAirDate = firstAirDate,
            year = year,
            numberOfSeasons = numberOfSeasons,
            numberOfEpisodes = numberOfEpisodes,
            voteAverage = voteAverage,
            genres = genres?.map { it.name } ?: emptyList(),
            networks = networks?.map { it.name } ?: emptyList(),
            status = status,
            tagline = tagline,
            tvdbId = externalIds?.tvdbId
        )
    }
}
