package com.example.mediamanager.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Animation durations in milliseconds
 */
object AnimationDuration {
    const val PRESS = 100
    const val RELEASE = 150
    const val SEARCH_DEBOUNCE = 300
}

/**
 * Press animation scales
 */
object PressScale {
    const val BUTTON = 0.97f
    const val CARD = 0.98f
}

/**
 * Press animation opacity
 */
object PressOpacity {
    const val BUTTON = 0.8f
    const val CARD = 0.9f
}

/**
 * Modifier that adds a press animation effect to buttons.
 * Scales to 97% and reduces opacity to 80% when pressed while preserving ripple/focus indication.
 *
 * @param onClick Callback when the item is clicked
 * @param enabled Whether the button is enabled
 */
@Composable
fun Modifier.buttonPressEffect(
    onClick: () -> Unit,
    enabled: Boolean = true
): Modifier = pressEffect(
    onClick = onClick,
    enabled = enabled,
    pressedScale = PressScale.BUTTON,
    pressedAlpha = PressOpacity.BUTTON,
    labelPrefix = "button"
)

/**
 * Modifier that adds a press animation effect to cards.
 * Scales to 98% and reduces opacity to 90% when pressed while preserving ripple/focus indication.
 *
 * @param onClick Callback when the card is clicked
 * @param enabled Whether the card is clickable
 */
@Composable
fun Modifier.cardPressEffect(
    onClick: () -> Unit,
    enabled: Boolean = true
): Modifier = pressEffect(
    onClick = onClick,
    enabled = enabled,
    pressedScale = PressScale.CARD,
    pressedAlpha = PressOpacity.CARD,
    labelPrefix = "card"
)

/**
 * Modifier that adds a subtle press animation for media cards (posters).
 * Uses the card press effect values.
 */
@Composable
fun Modifier.mediaPressEffect(
    onClick: () -> Unit
): Modifier = cardPressEffect(onClick = onClick)

@Composable
private fun Modifier.pressEffect(
    onClick: () -> Unit,
    enabled: Boolean,
    pressedScale: Float,
    pressedAlpha: Float,
    labelPrefix: String
): Modifier {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = tween(durationMillis = if (isPressed) AnimationDuration.PRESS else AnimationDuration.RELEASE),
        label = "${labelPrefix}Scale"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedAlpha else 1f,
        animationSpec = tween(durationMillis = if (isPressed) AnimationDuration.PRESS else AnimationDuration.RELEASE),
        label = "${labelPrefix}Alpha"
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick
        )
}
