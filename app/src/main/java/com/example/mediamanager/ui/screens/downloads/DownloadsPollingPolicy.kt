package com.example.mediamanager.ui.screens.downloads

/**
 * Port of iOS `DownloadsPollingPolicy`: the SABnzbd queue is polled every five seconds only
 * while the Downloads screen is visible, its Active segment is selected, the app is in the
 * foreground and SABnzbd is configured.
 */
object DownloadsPollingPolicy {
    const val REFRESH_INTERVAL_MS = 5_000L

    fun shouldPoll(
        isViewVisible: Boolean,
        isViewingActiveQueue: Boolean,
        isAppInForeground: Boolean,
        isSabConfigured: Boolean
    ): Boolean = isViewVisible && isViewingActiveQueue && isAppInForeground && isSabConfigured
}
