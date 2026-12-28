package com.example.mediamanager.tasker.model

import com.joaomgcd.taskerpluginlibrary.input.TaskerInputField
import com.joaomgcd.taskerpluginlibrary.input.TaskerInputRoot

/**
 * Base input class for all Tasker actions.
 *
 * Numeric ID fields are stored as nullable Strings so Tasker variables such as
 * `%movie_id`, `%series_id`, `%tmdb_id`, `%tvdb_id`, and `%profile_id` are preserved
 * across save/edit cycles and substituted by Tasker before parsing at runtime.
 */
@TaskerInputRoot
class TaskerActionInput @JvmOverloads constructor(
    @field:TaskerInputField("action", labelResIdName = "tasker_input_action")
    var action: String? = null,

    @field:TaskerInputField("movieId", labelResIdName = "tasker_input_movie_id")
    var movieId: String? = null,

    @field:TaskerInputField("seriesId", labelResIdName = "tasker_input_series_id")
    var seriesId: String? = null,

    @field:TaskerInputField("tmdbId", labelResIdName = "tasker_input_tmdb_id")
    var tmdbId: String? = null,

    @field:TaskerInputField("tvdbId", labelResIdName = "tasker_input_tvdb_id")
    var tvdbId: String? = null,

    @field:TaskerInputField("searchQuery", labelResIdName = "tasker_input_search_query")
    var searchQuery: String? = null,

    @field:TaskerInputField("qualityProfileId", labelResIdName = "tasker_input_quality_profile")
    var qualityProfileId: String? = null,

    @field:TaskerInputField("rootFolderPath", labelResIdName = "tasker_input_root_folder")
    var rootFolderPath: String? = null,

    @field:TaskerInputField("monitored", labelResIdName = "tasker_input_monitored")
    var monitored: Boolean = true,

    @field:TaskerInputField("searchAfterAdd", labelResIdName = "tasker_input_search_after_add")
    var searchAfterAdd: Boolean = true,

    @field:TaskerInputField("title", labelResIdName = "tasker_input_title")
    var title: String? = null
)
