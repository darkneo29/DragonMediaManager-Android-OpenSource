package com.example.mediamanager.data.repository

import com.example.mediamanager.domain.model.LogRecord
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieHistoryRecord
import com.example.mediamanager.domain.model.MovieRelease
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.ServiceBackup
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.ArrQueueItem
import com.example.mediamanager.domain.model.ArrServiceConfig
import com.example.mediamanager.domain.model.ManualImportItem
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.domain.model.ArrHealthWarning
import com.example.mediamanager.domain.model.ArrUpdateStatus
import com.example.mediamanager.util.Resource

interface RadarrRepository {
    suspend fun testConnection(baseUrl: String, apiKey: String): Resource<Boolean>
    suspend fun getMovies(forceRefresh: Boolean = false): Resource<List<Movie>>
    suspend fun getCalendarMovies(start: String, end: String): Resource<List<Movie>>
    suspend fun getMovieById(id: Int, forceRefresh: Boolean = false): Resource<Movie>
    suspend fun searchMovies(term: String): Resource<List<Movie>>
    suspend fun addMovie(
        title: String,
        tmdbId: Int,
        qualityProfileId: Int,
        rootFolderPath: String,
        monitorMode: String,
        minimumAvailability: String,
        searchForMovie: Boolean,
        addMethod: String = "manual",
        tags: List<Int> = emptyList()
    ): Resource<Movie>
    suspend fun updateMovie(movie: Movie, moveFiles: Boolean = false): Resource<Movie>
    suspend fun deleteMovie(id: Int, deleteFiles: Boolean, addImportExclusion: Boolean = false): Resource<Unit>
    suspend fun getQualityProfiles(forceRefresh: Boolean = false): Resource<List<QualityProfile>>
    suspend fun getRootFolders(forceRefresh: Boolean = false): Resource<List<RootFolder>>
    suspend fun getQueueItems(): Resource<List<ArrQueueItem>>
    suspend fun removeQueueItem(id: Int, blocklist: Boolean): Resource<Unit>
    suspend fun getTags(forceRefresh: Boolean = false): Resource<List<MediaTag>>
    suspend fun getCollections(): Resource<List<RadarrCollection>>
    suspend fun updateCollection(collection: RadarrCollection): Resource<RadarrCollection>
    suspend fun getManualImports(folder: String): Resource<List<ManualImportItem>>
    suspend fun importManually(paths: List<String>): Resource<Unit>
    suspend fun getIndexers(): Resource<List<ArrServiceConfig>>
    suspend fun updateIndexer(id: Int, enabled: Boolean, priority: Int): Resource<Unit>
    suspend fun testAllIndexers(): Resource<Unit>
    suspend fun getDownloadClients(): Resource<List<ArrServiceConfig>>
    suspend fun updateDownloadClient(id: Int, enabled: Boolean, priority: Int): Resource<Unit>
    suspend fun testAllDownloadClients(): Resource<Unit>
    suspend fun getHealthWarnings(): Resource<List<ArrHealthWarning>>
    suspend fun getUpdateStatus(): Resource<ArrUpdateStatus>

    // Movie management commands
    suspend fun searchMovie(movieId: Int): Resource<Unit>
    suspend fun refreshMovie(movieId: Int): Resource<Unit>
    suspend fun renameMovieFiles(movieId: Int): Resource<Unit>
    suspend fun deleteMovieFile(fileId: Int): Resource<Unit>

    // Library file management & bulk editing
    suspend fun getMovieFiles(movieId: Int): Resource<List<com.example.mediamanager.domain.model.MovieFile>>
    suspend fun getMovieFileIdentity(fileId: Int): Resource<com.example.mediamanager.domain.model.MediaFileIdentity>
    suspend fun getMovieDownloadHistory(movieId: Int): Resource<List<com.example.mediamanager.domain.model.MediaDownloadHistory>>
    suspend fun markHistoryFailed(historyId: Int): Resource<Unit>
    suspend fun editMovies(ids: List<Int>, monitored: Boolean? = null, qualityProfileId: Int? = null): Resource<Unit>
    suspend fun deleteMovies(ids: List<Int>, deleteFiles: Boolean, addImportExclusion: Boolean = false): Resource<Unit>
    suspend fun searchMoviesById(ids: List<Int>): Resource<Unit>
    suspend fun updateCollectionOptions(
        id: Int,
        monitored: Boolean? = null,
        monitorMovies: Boolean? = null,
        searchOnAdd: Boolean? = null
    ): Resource<Unit>

    // Manual search / releases
    suspend fun getReleasesForMovie(movieId: Int): Resource<List<MovieRelease>>
    suspend fun grabRelease(guid: String, indexerId: Int): Resource<Unit>

    // History
    suspend fun getMovieHistory(movieId: Int): Resource<List<MovieHistoryRecord>>

    // Wanted/Missing
    suspend fun getWantedMissing(): Resource<List<WantedItem.Movie>>
    suspend fun getWantedCutoff(): Resource<List<WantedItem.Movie>>

    // Troubleshooting
    suspend fun getLogs(limit: Int = 10): Resource<List<LogRecord>>
    suspend fun getBackups(): Resource<List<ServiceBackup>>
    suspend fun restoreBackup(id: Int): Resource<Unit>

    // Downloads activity
    /** Most recent `api/v3/history` records (first page, newest first). */
    suspend fun getActivityHistory(pageSize: Int = 50): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>>
    /** All `api/v3/blocklist` records (paged up to [com.example.mediamanager.data.remote.ArrPagination] cap). */
    suspend fun getBlocklist(): Resource<List<com.example.mediamanager.domain.model.ArrActivityRecord>>
    suspend fun deleteBlocklistItem(id: Int): Resource<Unit>
}
