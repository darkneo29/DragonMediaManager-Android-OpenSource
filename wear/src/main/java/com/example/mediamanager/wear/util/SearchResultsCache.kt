package com.example.mediamanager.wear.util

import com.example.mediamanager.wear.data.dto.MovieLookupDto
import com.example.mediamanager.wear.data.dto.SeriesLookupDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchResultsCache @Inject constructor() {
    @Volatile
    private var _movieResults: List<MovieLookupDto> = emptyList()
    val movieResults: List<MovieLookupDto> get() = _movieResults

    @Volatile
    private var _seriesResults: List<SeriesLookupDto> = emptyList()
    val seriesResults: List<SeriesLookupDto> get() = _seriesResults

    @Synchronized
    fun setMovieResults(results: List<MovieLookupDto>) {
        _movieResults = results
    }

    @Synchronized
    fun setSeriesResults(results: List<SeriesLookupDto>) {
        _seriesResults = results
    }

    @Synchronized
    fun clear() {
        _movieResults = emptyList()
        _seriesResults = emptyList()
    }
}
