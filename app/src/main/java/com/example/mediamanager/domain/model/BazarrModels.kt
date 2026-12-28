package com.example.mediamanager.domain.model

data class BazarrSubtitleLanguage(
    val name: String,
    val code2: String,
    val code3: String,
    val forced: Boolean,
    val hi: Boolean,
    val path: String? = null,
    val fileSize: Long? = null
)

sealed class BazarrWantedItem {
    abstract val title: String
    abstract val missingSubtitles: List<BazarrSubtitleLanguage>

    data class Movie(
        val radarrId: Int,
        override val title: String,
        val sceneName: String,
        val tags: List<String>,
        override val missingSubtitles: List<BazarrSubtitleLanguage>
    ) : BazarrWantedItem()

    data class Episode(
        val sonarrSeriesId: Int,
        val sonarrEpisodeId: Int,
        val seriesTitle: String,
        val episodeNumber: String,
        val episodeTitle: String,
        val sceneName: String,
        val tags: List<String>,
        val seriesType: String,
        override val missingSubtitles: List<BazarrSubtitleLanguage>
    ) : BazarrWantedItem() {
        override val title: String
            get() = "$seriesTitle - $episodeNumber - $episodeTitle"
    }
}

data class BazarrMovieSubtitleState(
    val radarrId: Int,
    val title: String,
    val subtitles: List<BazarrSubtitleLanguage>,
    val missingSubtitles: List<BazarrSubtitleLanguage>
)

data class BazarrEpisodeSubtitleState(
    val sonarrEpisodeId: Int,
    val sonarrSeriesId: Int,
    val title: String,
    val season: Int,
    val episode: Int,
    val subtitles: List<BazarrSubtitleLanguage>,
    val missingSubtitles: List<BazarrSubtitleLanguage>
)

data class BazarrWantedCounts(
    val episodes: Int,
    val movies: Int
)

/**
 * Wraps a paginated Bazarr wanted response, surfacing the total count
 * for future pagination support in the UI.
 */
data class BazarrWantedResult<T>(
    val items: List<T>,
    val total: Int
)
