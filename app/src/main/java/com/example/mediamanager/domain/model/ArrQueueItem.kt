package com.example.mediamanager.domain.model

data class ArrQueueItem(
    val id: Int,
    val service: String,
    val title: String,
    val status: String,
    val trackedStatus: String,
    val size: Long,
    val sizeLeft: Long,
    val timeLeft: String,
    val movieId: Int? = null,
    val seriesId: Int? = null,
    val episodeId: Int? = null,
    val trackedState: String = "",
    val statusMessages: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    /** Tracked download warnings/errors (iOS `hasIssue`). */
    val hasIssue: Boolean
        get() = trackedStatus.equals("warning", true) || trackedStatus.equals("error", true)

    /** iOS `statusDisplay`: tracked state when present, else the raw status, capitalised. */
    val statusDisplay: String
        get() = trackedState.ifBlank { status }
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replaceFirstChar { it.uppercase() }

    val progress: Float
        get() = if (size <= 0L) 0f else ((size - sizeLeft).toFloat() / size.toFloat()).coerceIn(0f, 1f)
}
