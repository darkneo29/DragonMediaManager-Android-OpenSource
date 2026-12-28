package com.example.mediamanager.ui.screens.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardLayoutPolicyTest {

    @Test
    fun constrainedWindowsStackDashboardSections() {
        assertEquals(
            DashboardLayoutMode.STACKED,
            dashboardLayoutMode(
                availableWidthDp = 759f,
                hasVerticalSeparatingFold = false
            )
        )
    }

    @Test
    fun wideWindowsReserveASeparateSidebar() {
        assertEquals(
            DashboardLayoutMode.WIDE,
            dashboardLayoutMode(
                availableWidthDp = 760f,
                hasVerticalSeparatingFold = false
            )
        )
    }

    @Test
    fun separatingFoldAlwaysUsesHingeSafePanes() {
        assertEquals(
            DashboardLayoutMode.FOLD_SPLIT,
            dashboardLayoutMode(
                availableWidthDp = 600f,
                hasVerticalSeparatingFold = true
            )
        )
    }
}
