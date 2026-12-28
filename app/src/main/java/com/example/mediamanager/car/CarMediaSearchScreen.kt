package com.example.mediamanager.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.lifecycleScope
import com.example.mediamanager.domain.actions.AddMovieRequest
import com.example.mediamanager.domain.actions.AddSeriesRequest
import com.example.mediamanager.domain.actions.MediaActionResult
import com.example.mediamanager.domain.actions.MediaActionSource
import com.example.mediamanager.domain.actions.SearchMoviesRequest
import com.example.mediamanager.domain.actions.SearchSeriesRequest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal class CarMediaSearchScreen(
    carContext: CarContext,
    private val mediaType: CarMediaType,
    private val dependencies: CarAppDependencies
) : Screen(carContext) {

    private var state = SearchState()
    private var searchJob: Job? = null
    private val callback = object : SearchTemplate.SearchCallback {
        override fun onSearchTextChanged(searchText: String) {
            if (state.query == searchText) return

            searchJob?.cancel()
            val shouldInvalidate = state.isLoading ||
                state.results.isNotEmpty() ||
                state.error != null ||
                state.hasSubmittedSearch

            state = SearchState(
                query = searchText,
                isLoading = false,
                hasSubmittedSearch = false
            )

            if (shouldInvalidate) {
                invalidate()
            }
        }

        override fun onSearchSubmitted(searchText: String) {
            search(searchText)
        }
    }

    override fun onGetTemplate(): Template {
        val builder = SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint(mediaType.searchHint)
            .setShowKeyboardByDefault(false)

        if (state.query.isNotBlank()) builder.setInitialSearchText(state.query)
        if (state.isLoading) return builder.setLoading(true).build()

        val items = ItemList.Builder()
        when {
            state.error != null -> items.addItem(
                Row.Builder()
                    .setTitle("Search unavailable")
                    .addText(state.error ?: "Try again")
                    .build()
            )
            state.hasSubmittedSearch && state.query.isNotBlank() && state.results.isEmpty() -> items.addItem(
                Row.Builder()
                    .setTitle("No results")
                    .addText("Try a different title")
                    .build()
            )
            else -> state.results.take(listRowLimit()).forEach { result ->
                items.addItem(resultRow(result))
            }
        }

        return builder.setItemList(items.build()).build()
    }

    private fun listRowLimit(): Int {
        return runCatching {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
                .coerceAtLeast(1)
        }.getOrDefault(DEFAULT_LIST_LIMIT)
    }

    private fun resultRow(result: CarSearchResult): Row {
        val detail = buildList {
            result.year?.let { add(it.toString()) }
            result.secondaryText?.let(::add)
            if (result.isAlreadyAdded) add("Already in ${mediaType.serviceName}")
        }.joinToString(" · ").ifBlank { "Select to add" }

        return Row.Builder()
            .setTitle(result.title.ifBlank { "Unnamed" })
            .addText(detail)
            .setBrowsable(true)
            .setOnClickListener {
                if (result.isAlreadyAdded) {
                    screenManager.push(
                        CarMessageScreen(
                            carContext,
                            result.title,
                            "This ${mediaType.displayName.lowercase()} is already in ${mediaType.serviceName}."
                        )
                    )
                } else {
                    screenManager.push(CarAddConfirmationScreen(carContext, result, dependencies))
                }
            }
            .build()
    }

    private fun search(searchText: String) {
        val query = searchText.trim()
        if (query.isBlank()) return

        searchJob?.cancel()
        state = SearchState(query = query, isLoading = true, hasSubmittedSearch = true)
        invalidate()
        searchJob = lifecycleScope.launch {
            val result = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                when (mediaType) {
                    CarMediaType.MOVIE -> dependencies.mediaActionExecutor.execute(
                        SearchMoviesRequest(MediaActionSource.ANDROID_AUTO, query)
                    )
                    CarMediaType.TV_SHOW -> dependencies.mediaActionExecutor.execute(
                        SearchSeriesRequest(MediaActionSource.ANDROID_AUTO, query)
                    )
                }
            }

            state = when {
                result == null -> SearchState(
                    query = query,
                    hasSubmittedSearch = true,
                    error = "The search timed out. Check your server connection and try again."
                )
                !result.success -> SearchState(
                    query = query,
                    hasSubmittedSearch = true,
                    error = result.message
                )
                else -> SearchState(
                    query = query,
                    hasSubmittedSearch = true,
                    results = result.searchResults.mapNotNull { CarSearchResult.fromPayload(mediaType, it) }
                )
            }
            invalidate()
        }
    }

    private data class SearchState(
        val query: String = "",
        val isLoading: Boolean = false,
        val hasSubmittedSearch: Boolean = false,
        val results: List<CarSearchResult> = emptyList(),
        val error: String? = null
    )

    companion object {
        private const val SEARCH_TIMEOUT_MS = 12_000L
        private const val DEFAULT_LIST_LIMIT = 6
    }
}

internal class CarAddConfirmationScreen(
    carContext: CarContext,
    private val result: CarSearchResult,
    private val dependencies: CarAppDependencies
) : Screen(carContext) {

    private var state: CarAddState = CarAddState.Confirm

    override fun onGetTemplate(): Template {
        val current = state
        val message = when (current) {
            CarAddState.Confirm -> buildString {
                append("Add ${result.title}")
                result.year?.let { append(" ($it)") }
                append(" to ${result.mediaType.serviceName} using your saved quality profile, root folder, monitoring, and search defaults?")
            }
            CarAddState.Adding -> "Adding ${result.title} to ${result.mediaType.serviceName}…"
            is CarAddState.Complete -> current.message
        }

        val builder = MessageTemplate.Builder(message)
            .setTitle(
                when (current) {
                    CarAddState.Confirm -> "Confirm add"
                    CarAddState.Adding -> "Adding ${result.mediaType.displayName}"
                    is CarAddState.Complete -> if (current.success) "Added" else "Could not add"
                }
            )
            .setHeaderAction(Action.BACK)

        when (current) {
            CarAddState.Confirm -> builder.addAction(
                Action.Builder()
                    .setTitle("Add")
                    .setOnClickListener(::addMedia)
                    .build()
            )
            CarAddState.Adding -> Unit
            is CarAddState.Complete -> {
                if (!current.success) {
                    builder.addAction(
                        Action.Builder()
                            .setTitle("Try again")
                            .setOnClickListener(::addMedia)
                            .build()
                    )
                }
                builder.addAction(
                    Action.Builder()
                        .setTitle("Done")
                        .setOnClickListener { screenManager.popToRoot() }
                        .build()
                )
            }
        }

        return builder.build()
    }

    private fun addMedia() {
        if (state == CarAddState.Adding) return
        state = CarAddState.Adding
        invalidate()
        lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
            // Complete an in-flight add even if the driver navigates back before the server responds.
            val actionResult = withContext(NonCancellable) {
                val settings = dependencies.settingsRepository.getCurrentSettings()
                withTimeoutOrNull(ADD_TIMEOUT_MS) {
                    when (result.mediaType) {
                        CarMediaType.MOVIE -> {
                            val defaults = settings.movieAddDefaults
                            dependencies.mediaActionExecutor.execute(
                                AddMovieRequest(
                                    source = MediaActionSource.ANDROID_AUTO,
                                    tmdbId = result.sourceId,
                                    title = result.title,
                                    qualityProfileId = null,
                                    rootFolderPath = null,
                                    monitored = defaults.monitorMode != "none",
                                    searchAfterAdd = defaults.searchForMovie
                                )
                            )
                        }
                        CarMediaType.TV_SHOW -> {
                            val defaults = settings.seriesAddDefaults
                            dependencies.mediaActionExecutor.execute(
                                AddSeriesRequest(
                                    source = MediaActionSource.ANDROID_AUTO,
                                    tvdbId = result.sourceId,
                                    title = result.title,
                                    qualityProfileId = null,
                                    rootFolderPath = null,
                                    monitored = defaults.monitorMode != "none",
                                    searchAfterAdd = defaults.searchForMissingEpisodes,
                                    seriesType = defaults.seriesType
                                )
                            )
                        }
                    }
                }
            }
            state = actionResult.toAddState(result)
            invalidate()
        }
    }

    companion object {
        private const val ADD_TIMEOUT_MS = 20_000L
    }
}

private sealed interface CarAddState {
    data object Confirm : CarAddState
    data object Adding : CarAddState
    data class Complete(val success: Boolean, val message: String) : CarAddState
}

private fun MediaActionResult?.toAddState(result: CarSearchResult): CarAddState {
    return when {
        this == null -> CarAddState.Complete(
            success = false,
            message = "Adding ${result.title} timed out. Check ${result.mediaType.serviceName} and try again."
        )
        success -> CarAddState.Complete(true, message)
        else -> CarAddState.Complete(false, message)
    }
}
