package com.example.mediamanager.ui.screens.dashboard

internal enum class DashboardLayoutMode {
    STACKED,
    WIDE,
    FOLD_SPLIT
}

/**
 * Chooses a dashboard composition from the width that remains after app navigation
 * has been laid out. Keeping this policy independent from the device name makes it
 * react correctly to split screen, freeform windows, tablets, and fold posture changes.
 */
internal fun dashboardLayoutMode(
    availableWidthDp: Float,
    hasVerticalSeparatingFold: Boolean
): DashboardLayoutMode {
    if (hasVerticalSeparatingFold) return DashboardLayoutMode.FOLD_SPLIT

    return if (availableWidthDp >= 760f) {
        DashboardLayoutMode.WIDE
    } else {
        DashboardLayoutMode.STACKED
    }
}
