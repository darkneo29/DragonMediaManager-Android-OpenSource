package com.example.mediamanager.ui.screens.downloads

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** Whether the hosting destination is visible and whether the app (activity) is in the foreground. */
data class ScreenVisibility(val isVisible: Boolean, val isAppInForeground: Boolean) {
    val isActive: Boolean get() = isVisible && isAppInForeground
}

/**
 * Visibility follows the current [LocalLifecycleOwner] (the navigation back-stack entry) and
 * foreground state follows the hosting activity's lifecycle.
 */
@Composable
fun rememberScreenVisibility(): ScreenVisibility {
    val destinationOwner = LocalLifecycleOwner.current
    val destinationState by destinationOwner.lifecycle.currentStateAsState()
    val activityOwner = LocalContext.current.findLifecycleOwner() ?: destinationOwner
    val appState by activityOwner.lifecycle.currentStateAsState()
    return ScreenVisibility(
        isVisible = destinationState.isAtLeast(Lifecycle.State.STARTED),
        isAppInForeground = appState.isAtLeast(Lifecycle.State.STARTED)
    )
}

private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}
