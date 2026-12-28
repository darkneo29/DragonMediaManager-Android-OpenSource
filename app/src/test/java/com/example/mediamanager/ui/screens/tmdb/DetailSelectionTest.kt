package com.example.mediamanager.ui.screens.tmdb

import androidx.lifecycle.ViewModelStore
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.testutil.*
import com.example.mediamanager.util.Resource
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*

@OptIn(ExperimentalCoroutinesApi::class)
class DetailSelectionTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun slowPreviousTitleCannotReplaceCurrentTitleResult() = runTest {
        var canceled = 0
        val repository = fakeRepository<TmdbRepository> { _, args -> suspendAnswer(args) {
            if (args[0] == 1) {
                try { delay(1_000) } finally { canceled++ }
                Resource.Error<Any>("Old title")
            } else Resource.Error<Any>("Current title")
        } }
        val movies = TmdbMovieDetailViewModel(repository)
        val shows = TmdbTVShowDetailViewModel(repository)
        val store = ViewModelStore().also { it.put("movies", movies); it.put("shows", shows) }
        try {
            movies.loadMovie(1); shows.loadTVShow(1); runCurrent()
            movies.loadMovie(2); shows.loadTVShow(2); runCurrent()
            advanceTimeBy(1_100); runCurrent()
            assertEquals(2, canceled)
            assertEquals("Current title", movies.uiState.value.error)
            assertEquals("Current title", shows.uiState.value.error)
            assertFalse(movies.uiState.value.isLoading)
            assertFalse(shows.uiState.value.isLoading)
        } finally { store.clear() }
    }
}
