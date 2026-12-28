package com.example.mediamanager.domain.model

data class Download(
    val id: String,
    val name: String,
    val status: DownloadStatus,
    val progress: Float,
    val size: String,
    val sizeLeft: String,
    val eta: String,
    val speed: String,
    val category: String,
    /** SABnzbd slot `timeleft` (h:mm:ss); [eta] is the wall-clock completion time. */
    val timeLeft: String = "",
    val totalMb: Double = 0.0,
    val leftMb: Double = 0.0
)

enum class DownloadStatus {
    DOWNLOADING,
    PAUSED,
    QUEUED,
    COMPLETED,
    FAILED,
    EXTRACTING,
    VERIFYING;

    companion object {
        fun fromString(status: String?): DownloadStatus {
            return when (status?.lowercase()) {
                "downloading" -> DOWNLOADING
                "paused" -> PAUSED
                "queued" -> QUEUED
                "completed" -> COMPLETED
                "failed" -> FAILED
                "extracting" -> EXTRACTING
                "verifying" -> VERIFYING
                else -> QUEUED
            }
        }
    }
}

data class HistoryItem(
    val id: String,
    val name: String,
    val status: String,
    val size: String,
    val completedTimestamp: Long,
    val downloadTime: Int,
    val category: String,
    val failMessage: String?
)

data class QueueStatus(
    val isPaused: Boolean,
    val speed: String,
    val sizeLeft: String,
    val timeLeft: String,
    val downloads: List<Download>,
    /** Current speed from `kbpersec`, in bytes per second. */
    val speedBytesPerSec: Long = 0L
)
