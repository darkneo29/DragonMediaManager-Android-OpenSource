package com.example.mediamanager.alerts

import com.example.mediamanager.domain.model.AlertRuntimeState
import com.example.mediamanager.domain.model.OperationsSnapshot

internal fun OperationsSnapshot.downloadsCompletedSince(previous: AlertRuntimeState): Boolean =
    sabQueueAvailable && previous.previousSabQueueCount > 0 && sabQueueCount == 0

/** A failed read is unknown, never an empty queue or a new zero-count baseline. */
internal fun AlertRuntimeState.withSuccessfulMeasurements(snapshot: OperationsSnapshot) = copy(
    previousSabQueueCount = if (snapshot.sabQueueAvailable) snapshot.sabQueueCount else previousSabQueueCount,
    previousWantedCount = if (snapshot.wantedCountsAvailable) snapshot.missingCount else previousWantedCount,
    previousSubtitleCount = if (snapshot.subtitleCountAvailable) snapshot.subtitleProblemCount else previousSubtitleCount,
    previousServerOnline = snapshot.serverOnline ?: previousServerOnline
)
