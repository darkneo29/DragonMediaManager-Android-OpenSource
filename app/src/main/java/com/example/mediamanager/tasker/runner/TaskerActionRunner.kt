package com.example.mediamanager.tasker.runner

import android.content.Context
import com.example.mediamanager.domain.actions.AddMovieRequest
import com.example.mediamanager.domain.actions.AddSeriesRequest
import com.example.mediamanager.domain.actions.GetDownloadQueueRequest
import com.example.mediamanager.domain.actions.GetMovieCountRequest
import com.example.mediamanager.domain.actions.GetMovieInfoRequest
import com.example.mediamanager.domain.actions.GetSeriesCountRequest
import com.example.mediamanager.domain.actions.GetSeriesInfoRequest
import com.example.mediamanager.domain.actions.GetSubtitleGapCountRequest
import com.example.mediamanager.domain.actions.GetSubtitleWantedListRequest
import com.example.mediamanager.domain.actions.GetWantedCountRequest
import com.example.mediamanager.domain.actions.MediaActionExecutor
import com.example.mediamanager.domain.actions.MediaActionRequest
import com.example.mediamanager.domain.actions.MediaActionResult
import com.example.mediamanager.domain.actions.MediaActionSource
import com.example.mediamanager.domain.actions.RefreshMoviesRequest
import com.example.mediamanager.domain.actions.RefreshSeriesRequest
import com.example.mediamanager.domain.actions.SearchAllMissingSubtitlesRequest
import com.example.mediamanager.domain.actions.SearchMoviesRequest
import com.example.mediamanager.domain.actions.SearchSeriesRequest
import com.example.mediamanager.domain.actions.TestConnectionsRequest
import com.example.mediamanager.domain.actions.TriggerMovieSearchRequest
import com.example.mediamanager.domain.actions.TriggerSeriesSearchRequest
import com.example.mediamanager.tasker.TaskerAction
import com.example.mediamanager.tasker.di.TaskerEntryPoint
import com.example.mediamanager.tasker.model.TaskerActionInput
import com.example.mediamanager.tasker.model.TaskerActionOutput
import com.google.gson.Gson
import com.joaomgcd.taskerpluginlibrary.action.TaskerPluginRunnerAction
import com.joaomgcd.taskerpluginlibrary.input.TaskerInput
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResult
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultError
import com.joaomgcd.taskerpluginlibrary.runner.TaskerPluginResultSucess
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

private typealias ActionResult = TaskerPluginResult<TaskerActionOutput>

/**
 * Adapts Tasker plugin calls into the app's stable internal media action layer.
 */
class TaskerActionRunner : TaskerPluginRunnerAction<TaskerActionInput, TaskerActionOutput>() {

    private lateinit var mediaActionExecutor: MediaActionExecutor
    private val gson = Gson()

    @Suppress("UNCHECKED_CAST")
    private fun errorResult(code: Int, message: String): ActionResult =
        TaskerPluginResultError(code, message) as ActionResult

    private fun successResult(output: TaskerActionOutput): ActionResult =
        TaskerPluginResultSucess(output)

    private fun initDependencies(context: Context) {
        if (!::mediaActionExecutor.isInitialized) {
            val entryPoint = EntryPointAccessors.fromApplication(
                context.applicationContext,
                TaskerEntryPoint::class.java
            )
            mediaActionExecutor = entryPoint.mediaActionExecutor()
        }
    }

    override fun run(
        context: Context,
        input: TaskerInput<TaskerActionInput>
    ): ActionResult {
        initDependencies(context)

        val actionInput = input.regular
        val actionName = actionInput.action ?: return errorResult(1, "No action specified")
        val action = TaskerAction.fromDisplayName(actionName)
            ?: return errorResult(2, "Unknown action: $actionName")

        return try {
            runBlocking {
                withTimeout(ACTION_TIMEOUT_MS) {
                    val request = actionInput.toMediaActionRequest(action)
                    val result = mediaActionExecutor.execute(request)
                    result.toTaskerResult()
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            errorResult(97, "Action interrupted")
        } catch (_: TimeoutCancellationException) {
            errorResult(98, "Action timed out after ${ACTION_TIMEOUT_MS / 1000}s")
        } catch (e: IllegalArgumentException) {
            errorResult(3, e.message ?: "Invalid action input")
        } catch (e: Exception) {
            errorResult(99, "Error: ${e.message}")
        }
    }

    private fun MediaActionResult.toTaskerResult(): ActionResult {
        if (!success) {
            return errorResult(10, message)
        }

        val outputSuccess = payload["allConnected"] as? Boolean ?: success
        val payloadTitle = payload["title"] as? String
        val payloadYear = payload["year"] as? Int ?: 0
        val payloadStatus = payload["status"] as? String
        val connections = payload["connections"]

        return successResult(
            TaskerActionOutput(
                success = outputSuccess,
                message = message,
                count = count,
                data = if (payload.isNotEmpty()) gson.toJson(payload) else null,
                movieTitle = if (metadata.id.contains("movie")) payloadTitle else null,
                movieYear = if (metadata.id.contains("movie")) payloadYear else 0,
                movieStatus = if (metadata.id.contains("movie")) payloadStatus else null,
                seriesTitle = if (metadata.id.contains("series")) payloadTitle else null,
                seriesYear = if (metadata.id.contains("series")) payloadYear else 0,
                seriesStatus = if (metadata.id.contains("series")) payloadStatus else null,
                downloadCount = (payload["downloadCount"] as? Int) ?: if (metadata.id == "get_download_queue") count else 0,
                downloadSpeed = payload["speed"] as? String,
                wantedCount = if (metadata.id == "get_wanted_count") count else 0,
                searchResults = if (searchResults.isNotEmpty()) gson.toJson(searchResults) else null,
                connectionStatus = if (connections != null) gson.toJson(connections) else null
            )
        )
    }

    companion object {
        internal const val ACTION_TIMEOUT_MS = 30_000L
    }
}

internal fun parseTaskerInt(fieldName: String, raw: String?): Int? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return trimmed.toIntOrNull()
        ?: throw IllegalArgumentException("Invalid $fieldName: $trimmed")
}

internal fun TaskerActionInput.toMediaActionRequest(action: TaskerAction): MediaActionRequest {
    val source = MediaActionSource.TASKER
    return when (action) {
        TaskerAction.GET_MOVIE_COUNT -> GetMovieCountRequest(source)
        TaskerAction.GET_MOVIE_INFO -> GetMovieInfoRequest(source, parseTaskerInt("Movie ID", movieId))
        TaskerAction.SEARCH_MOVIES -> SearchMoviesRequest(source, searchQuery)
        TaskerAction.ADD_MOVIE -> AddMovieRequest(
            source = source,
            tmdbId = parseTaskerInt("TMDB ID", tmdbId),
            title = title,
            qualityProfileId = parseTaskerInt("Quality Profile ID", qualityProfileId),
            rootFolderPath = rootFolderPath,
            monitored = monitored,
            searchAfterAdd = searchAfterAdd
        )
        TaskerAction.TRIGGER_MOVIE_SEARCH -> TriggerMovieSearchRequest(source, parseTaskerInt("Movie ID", movieId))
        TaskerAction.REFRESH_MOVIES -> RefreshMoviesRequest(source)
        TaskerAction.GET_SERIES_COUNT -> GetSeriesCountRequest(source)
        TaskerAction.GET_SERIES_INFO -> GetSeriesInfoRequest(source, parseTaskerInt("Series ID", seriesId))
        TaskerAction.SEARCH_SERIES -> SearchSeriesRequest(source, searchQuery)
        TaskerAction.ADD_SERIES -> AddSeriesRequest(
            source = source,
            tvdbId = parseTaskerInt("TVDB ID", tvdbId),
            title = title,
            qualityProfileId = parseTaskerInt("Quality Profile ID", qualityProfileId),
            rootFolderPath = rootFolderPath,
            monitored = monitored,
            searchAfterAdd = searchAfterAdd
        )
        TaskerAction.TRIGGER_SERIES_SEARCH -> TriggerSeriesSearchRequest(source, parseTaskerInt("Series ID", seriesId))
        TaskerAction.REFRESH_SERIES -> RefreshSeriesRequest(source)
        TaskerAction.GET_DOWNLOAD_QUEUE -> GetDownloadQueueRequest(source)
        TaskerAction.GET_WANTED_COUNT -> GetWantedCountRequest(source)
        TaskerAction.GET_SUBTITLE_GAP_COUNT -> GetSubtitleGapCountRequest(source)
        TaskerAction.SEARCH_ALL_MISSING_SUBTITLES -> SearchAllMissingSubtitlesRequest(source)
        TaskerAction.GET_SUBTITLE_WANTED_LIST -> GetSubtitleWantedListRequest(source)
        TaskerAction.TEST_CONNECTION -> TestConnectionsRequest(source)
    }
}
