package com.example.mediamanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.components.adaptive.AdaptiveInlineContent
import com.example.mediamanager.ui.components.adaptive.AdaptivePanePreference
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Toast colour/icon variants (iOS `ToastStyle`). */
enum class ToastStyle(val backgroundColor: Color, val icon: ImageVector) {
    Success(com.example.mediamanager.ui.theme.Success, Icons.Filled.CheckCircle),
    Info(com.example.mediamanager.ui.theme.Info, Icons.Filled.Info),
    Warning(com.example.mediamanager.ui.theme.Warning, Icons.Filled.Warning),
    Error(com.example.mediamanager.ui.theme.Error, Icons.Filled.Cancel)
}

/** One toast message. [id] makes repeated identical messages re-trigger the timer. */
data class ToastMessage(
    val message: String,
    val style: ToastStyle,
    val durationMs: Long,
    val id: Long
)

/**
 * App-wide toast controller. Obtain with `LocalToastState.current` and call [show].
 * Showing a new toast replaces the current one.
 */
@Stable
class ToastState {
    private var nextId = 0L

    /** The toast currently displayed, or null. */
    var current: ToastMessage? by mutableStateOf(null)
        private set

    /**
     * Shows a toast at the top of the screen.
     * @param message Text to display
     * @param style Success (default), Info, Warning or Error
     * @param durationMs How long it stays visible (default 3000ms)
     */
    fun show(message: String, style: ToastStyle = ToastStyle.Success, durationMs: Long = DEFAULT_DURATION_MS) {
        current = ToastMessage(message = message, style = style, durationMs = durationMs, id = nextId++)
    }

    fun success(message: String) = show(message, ToastStyle.Success)
    fun info(message: String) = show(message, ToastStyle.Info)
    fun warning(message: String) = show(message, ToastStyle.Warning)
    fun error(message: String) = show(message, ToastStyle.Error, ERROR_DURATION_MS)

    /** Hides the current toast immediately. */
    fun dismiss() {
        current = null
    }

    internal fun dismiss(id: Long) {
        if (current?.id == id) current = null
    }

    companion object {
        const val DEFAULT_DURATION_MS = 3_000L
        const val ERROR_DURATION_MS = 4_000L
    }
}

/**
 * Provides the app's [ToastState]. A default no-host instance is supplied so previews and
 * tests that don't wrap content in [ToastHost] still work (toasts are simply not shown).
 */
val LocalToastState = staticCompositionLocalOf { ToastState() }

/** Remembers a [ToastState] for use with [ToastHost]. */
@Composable
fun rememberToastState(): ToastState = remember { ToastState() }

/**
 * Wraps [content], provides [LocalToastState] and draws toasts sliding in from the top.
 * Installed once at the app root (MainActivity).
 */
@Composable
fun ToastHost(
    modifier: Modifier = Modifier,
    state: ToastState = rememberToastState(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalToastState provides state) {
        Box(modifier = modifier.fillMaxSize()) {
            content()
            ToastOverlay(state = state)
        }
    }
}

@Composable
private fun BoxScope.ToastOverlay(state: ToastState) {
    // Keep the last message around so the exit animation still has content.
    val lastShownHolder = remember { arrayOfNulls<ToastMessage>(1) }
    val current = state.current
    if (current != null) lastShownHolder[0] = current
    val lastShown = lastShownHolder[0]

    LaunchedEffect(current?.id) {
        val toast = current ?: return@LaunchedEffect
        delay(toast.durationMs)
        state.dismiss(toast.id)
    }

    AnimatedVisibility(
        visible = current != null,
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(top = Spacing.sm),
        enter = slideInVertically(tween(300)) { -it } + fadeIn(tween(300)),
        exit = slideOutVertically(tween(300)) { -it } + fadeOut(tween(300))
    ) {
        AdaptiveInlineContent(
            maxWidth = 600.dp,
            panePreference = AdaptivePanePreference.LARGEST
        ) { paneModifier ->
            lastShown?.let { toast ->
                ToastView(
                    message = toast.message,
                    style = toast.style,
                    modifier = paneModifier,
                    onClick = { state.dismiss(toast.id) }
                )
            }
        }
    }
}

/**
 * The toast pill itself (radius 12, status colour fill, white icon + text, coloured glow).
 * Exposed for screens that want to render an inline toast.
 */
@Composable
fun ToastView(
    message: String,
    style: ToastStyle,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .padding(horizontal = Spacing.md)
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = style.backgroundColor.copy(alpha = 0.3f),
                spotColor = style.backgroundColor.copy(alpha = 0.3f)
            )
            .background(style.backgroundColor, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = message,
            style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
            color = Color.White,
            modifier = Modifier.weight(1f)
        )
    }
}
