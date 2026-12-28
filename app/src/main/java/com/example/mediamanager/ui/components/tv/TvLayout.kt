package com.example.mediamanager.ui.components.tv

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared sizing rules for 10-foot TV layouts.
 */
object TvLayout {
    @Composable
    @ReadOnlyComposable
    fun navigationDrawerWidth(): Dp {
        return when {
            screenWidthDp() >= 1600 -> 260.dp
            screenWidthDp() >= 1200 -> 232.dp
            else -> 208.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun horizontalPadding(): Dp {
        return when {
            screenWidthDp() >= 1600 -> 56.dp
            screenWidthDp() >= 1200 -> 44.dp
            else -> 32.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun verticalPadding(): Dp {
        return when {
            screenHeightDp() >= 900 -> 40.dp
            screenHeightDp() >= 720 -> 32.dp
            else -> 24.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun libraryGridMinWidth(): Dp {
        return when {
            screenWidthDp() >= 1600 -> 390.dp
            screenWidthDp() >= 1200 -> 360.dp
            else -> 320.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun bookshelfCardHeight(): Dp {
        return when {
            screenHeightDp() >= 900 -> 212.dp
            screenHeightDp() >= 720 -> 196.dp
            else -> 180.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun posterCardWidth(): Dp {
        return when {
            screenWidthDp() >= 1600 -> 176.dp
            screenWidthDp() >= 1200 -> 160.dp
            else -> 144.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    fun posterCardHeight(): Dp = posterCardWidth() * 1.5f

    @Composable
    @ReadOnlyComposable
    fun spotlightHeight(): Dp {
        return when {
            screenHeightDp() >= 900 -> 340.dp
            screenHeightDp() >= 720 -> 300.dp
            else -> 260.dp
        }
    }

    @Composable
    @ReadOnlyComposable
    private fun screenWidthDp(): Int = LocalConfiguration.current.screenWidthDp

    @Composable
    @ReadOnlyComposable
    private fun screenHeightDp(): Int = LocalConfiguration.current.screenHeightDp
}
