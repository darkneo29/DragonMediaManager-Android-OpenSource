package com.example.mediamanager.tasker.model

import com.joaomgcd.taskerpluginlibrary.output.TaskerOutputObject
import com.joaomgcd.taskerpluginlibrary.output.TaskerOutputVariable

/**
 * Output class for all Tasker actions
 * These variables will be available in Tasker after the action runs
 */
@TaskerOutputObject
class TaskerActionOutput @JvmOverloads constructor(
    @get:TaskerOutputVariable(
        name = "mm_success",
        labelResIdName = "tasker_output_success",
        htmlLabelResIdName = "tasker_output_success_desc"
    )
    var success: Boolean = false,

    @get:TaskerOutputVariable(
        name = "mm_message",
        labelResIdName = "tasker_output_message",
        htmlLabelResIdName = "tasker_output_message_desc"
    )
    var message: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_error",
        labelResIdName = "tasker_output_error",
        htmlLabelResIdName = "tasker_output_error_desc"
    )
    var error: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_count",
        labelResIdName = "tasker_output_count",
        htmlLabelResIdName = "tasker_output_count_desc"
    )
    var count: Int = 0,

    @get:TaskerOutputVariable(
        name = "mm_data",
        labelResIdName = "tasker_output_data",
        htmlLabelResIdName = "tasker_output_data_desc"
    )
    var data: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_movie_title",
        labelResIdName = "tasker_output_movie_title",
        htmlLabelResIdName = "tasker_output_movie_title_desc"
    )
    var movieTitle: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_movie_year",
        labelResIdName = "tasker_output_movie_year",
        htmlLabelResIdName = "tasker_output_movie_year_desc"
    )
    var movieYear: Int = 0,

    @get:TaskerOutputVariable(
        name = "mm_movie_status",
        labelResIdName = "tasker_output_movie_status",
        htmlLabelResIdName = "tasker_output_movie_status_desc"
    )
    var movieStatus: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_series_title",
        labelResIdName = "tasker_output_series_title",
        htmlLabelResIdName = "tasker_output_series_title_desc"
    )
    var seriesTitle: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_series_year",
        labelResIdName = "tasker_output_series_year",
        htmlLabelResIdName = "tasker_output_series_year_desc"
    )
    var seriesYear: Int = 0,

    @get:TaskerOutputVariable(
        name = "mm_series_status",
        labelResIdName = "tasker_output_series_status",
        htmlLabelResIdName = "tasker_output_series_status_desc"
    )
    var seriesStatus: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_download_count",
        labelResIdName = "tasker_output_download_count",
        htmlLabelResIdName = "tasker_output_download_count_desc"
    )
    var downloadCount: Int = 0,

    @get:TaskerOutputVariable(
        name = "mm_download_speed",
        labelResIdName = "tasker_output_download_speed",
        htmlLabelResIdName = "tasker_output_download_speed_desc"
    )
    var downloadSpeed: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_wanted_count",
        labelResIdName = "tasker_output_wanted_count",
        htmlLabelResIdName = "tasker_output_wanted_count_desc"
    )
    var wantedCount: Int = 0,

    @get:TaskerOutputVariable(
        name = "mm_search_results",
        labelResIdName = "tasker_output_search_results",
        htmlLabelResIdName = "tasker_output_search_results_desc"
    )
    var searchResults: String? = null,

    @get:TaskerOutputVariable(
        name = "mm_connection_status",
        labelResIdName = "tasker_output_connection_status",
        htmlLabelResIdName = "tasker_output_connection_status_desc"
    )
    var connectionStatus: String? = null
)
