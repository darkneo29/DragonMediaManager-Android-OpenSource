package com.example.mediamanager.domain.model

sealed class WantedItem {
    abstract val id: Int
    abstract val title: String
    abstract val posterUrl: String?
    abstract val airDate: String?
    abstract val kind: WantedKind

    data class Episode(
        override val id: Int,
        val seriesId: Int,
        val seriesTitle: String,
        val seasonNumber: Int,
        val episodeNumber: Int,
        val episodeTitle: String,
        override val posterUrl: String?,
        override val airDate: String?,
        override val kind: WantedKind = WantedKind.MISSING
    ) : WantedItem() {
        override val title: String
            get() = "$seriesTitle - S${seasonNumber.toString().padStart(2, '0')}E${episodeNumber.toString().padStart(2, '0')} - $episodeTitle"
    }

    data class Movie(
        override val id: Int,
        val movieTitle: String,
        val year: Int,
        override val posterUrl: String?,
        override val airDate: String?,
        override val kind: WantedKind = WantedKind.MISSING
    ) : WantedItem() {
        override val title: String
            get() = "$movieTitle ($year)"
    }
}

enum class WantedKind { MISSING, CUTOFF_UNMET }
