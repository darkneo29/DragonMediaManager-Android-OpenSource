package com.example.mediamanager.tasker

import com.example.mediamanager.domain.actions.AddMovieRequest
import com.example.mediamanager.domain.actions.AddSeriesRequest
import com.example.mediamanager.domain.actions.GetMovieInfoRequest
import com.example.mediamanager.tasker.activity.isTaskerActionConfigValid
import com.example.mediamanager.tasker.model.TaskerActionInput
import com.example.mediamanager.tasker.runner.toMediaActionRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskerConfigAndRunnerTest {

    @Test
    fun `search movies description references Radarr`() {
        assertTrue(TaskerAction.SEARCH_MOVIES.description.contains("Radarr"))
        assertFalse(TaskerAction.SEARCH_MOVIES.description.contains("TMDB"))
    }

    @Test
    fun `tasker input preserves variable strings without dropping them`() {
        val input = TaskerActionInput(
            action = TaskerAction.ADD_MOVIE.displayName,
            tmdbId = "%tmdb_id",
            qualityProfileId = "%profile_id",
            title = "%movie_title",
            rootFolderPath = "%root_folder"
        )

        assertEquals("%tmdb_id", input.tmdbId)
        assertEquals("%profile_id", input.qualityProfileId)
        assertEquals("%movie_title", input.title)
    }

    @Test
    fun `runner parses resolved integer strings into media action requests`() {
        val movieInput = TaskerActionInput(
            action = TaskerAction.ADD_MOVIE.displayName,
            tmdbId = " 603 ",
            qualityProfileId = "4",
            title = "The Matrix",
            rootFolderPath = "/movies",
            monitored = true,
            searchAfterAdd = false
        )
        val movieRequest = movieInput.toMediaActionRequest(TaskerAction.ADD_MOVIE) as AddMovieRequest
        assertEquals(603, movieRequest.tmdbId)
        assertEquals(4, movieRequest.qualityProfileId)
        assertEquals("The Matrix", movieRequest.title)
        assertFalse(movieRequest.searchAfterAdd)

        val seriesInput = TaskerActionInput(
            action = TaskerAction.ADD_SERIES.displayName,
            tvdbId = "81189",
            qualityProfileId = "",
            title = "Breaking Bad"
        )
        val seriesRequest = seriesInput.toMediaActionRequest(TaskerAction.ADD_SERIES) as AddSeriesRequest
        assertEquals(81189, seriesRequest.tvdbId)
        assertNull(seriesRequest.qualityProfileId)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `runner rejects unexpanded tasker variable at runtime`() {
        val input = TaskerActionInput(
            action = TaskerAction.GET_MOVIE_INFO.displayName,
            movieId = "%movie_id"
        )
        input.toMediaActionRequest(TaskerAction.GET_MOVIE_INFO) as GetMovieInfoRequest
    }

    @Test
    fun `config validation requires fields and accepts integers or tasker variables`() {
        assertFalse(isTaskerActionConfigValid(action = null))
        assertTrue(isTaskerActionConfigValid(action = TaskerAction.GET_MOVIE_COUNT))
        assertTrue(isTaskerActionConfigValid(action = TaskerAction.TEST_CONNECTION))

        assertFalse(isTaskerActionConfigValid(action = TaskerAction.GET_MOVIE_INFO, movieId = ""))
        assertFalse(isTaskerActionConfigValid(action = TaskerAction.GET_MOVIE_INFO, movieId = "abc"))
        assertTrue(isTaskerActionConfigValid(action = TaskerAction.GET_MOVIE_INFO, movieId = "42"))
        assertTrue(isTaskerActionConfigValid(action = TaskerAction.GET_MOVIE_INFO, movieId = "%movie_id"))

        assertFalse(isTaskerActionConfigValid(action = TaskerAction.SEARCH_MOVIES, searchQuery = "  "))
        assertTrue(isTaskerActionConfigValid(action = TaskerAction.SEARCH_MOVIES, searchQuery = "%query"))

        assertFalse(isTaskerActionConfigValid(action = TaskerAction.ADD_MOVIE, title = "Dune", tmdbId = ""))
        assertFalse(isTaskerActionConfigValid(action = TaskerAction.ADD_MOVIE, title = "", tmdbId = "438631"))
        assertFalse(
            isTaskerActionConfigValid(
                action = TaskerAction.ADD_MOVIE,
                title = "Dune",
                tmdbId = "438631",
                qualityProfileId = "bad"
            )
        )
        assertTrue(
            isTaskerActionConfigValid(
                action = TaskerAction.ADD_MOVIE,
                title = "Dune",
                tmdbId = "%tmdb_id",
                qualityProfileId = "%profile_id"
            )
        )
        assertTrue(
            isTaskerActionConfigValid(
                action = TaskerAction.ADD_SERIES,
                title = "Silo",
                tvdbId = "%tvdb_id"
            )
        )
    }
}
