package com.example.mediamanager.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.ui.theme.AnimationDuration
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.PressScale
import com.example.mediamanager.ui.theme.Radius

/** Visual variants for [GlowingButton] (matches iOS `GlowingButton.ButtonVariant`). */
enum class GlowingButtonVariant(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val glowColor: Color
) {
    /** Filled purple. */
    Primary(
        containerColor = com.example.mediamanager.ui.theme.Primary,
        contentColor = Color.White,
        borderColor = Color.Transparent,
        glowColor = com.example.mediamanager.ui.theme.Primary
    ),

    /** Transparent with a 2dp purple outline. */
    Secondary(
        containerColor = Color.Transparent,
        contentColor = com.example.mediamanager.ui.theme.Primary,
        borderColor = com.example.mediamanager.ui.theme.Primary,
        glowColor = com.example.mediamanager.ui.theme.Primary
    ),

    /** Filled red. */
    Destructive(
        containerColor = Error,
        contentColor = Color.White,
        borderColor = Color.Transparent,
        glowColor = Error
    )
}

/**
 * Full-width iOS-style button with a coloured glow shadow (alpha 0.3, radius 8, y 4),
 * strengthening while pressed (alpha 0.5, radius 12, y 6) and scaling to 97%.
 *
 * @param text Button label
 * @param onClick Click callback
 * @param modifier Modifier (button fills max width by default)
 * @param icon Optional leading icon
 * @param variant [GlowingButtonVariant.Primary], [GlowingButtonVariant.Secondary] or [GlowingButtonVariant.Destructive]
 * @param enabled Whether the button accepts clicks (disabled renders at 50% alpha without glow)
 * @param isLoading Shows a spinner instead of the label and ignores clicks
 * @param fillMaxWidth Set false to wrap content width
 */
@Composable
fun GlowingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    variant: GlowingButtonVariant = GlowingButtonVariant.Primary,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    fillMaxWidth: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val active = enabled && !isLoading
    val pressed = isPressed && active
    val shape = RoundedCornerShape(Radius.md)

    val scale by animateFloatAsState(
        targetValue = if (pressed) PressScale.BUTTON else 1f,
        animationSpec = tween(AnimationDuration.RELEASE),
        label = "glowingButtonScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0f
            pressed -> 0.5f
            else -> 0.3f
        },
        animationSpec = tween(AnimationDuration.RELEASE),
        label = "glowingButtonGlowAlpha"
    )
    val glowElevation by animateDpAsState(
        targetValue = if (pressed) 12.dp else 8.dp,
        animationSpec = tween(AnimationDuration.RELEASE),
        label = "glowingButtonGlowElevation"
    )

    val glow = variant.glowColor.copy(alpha = glowAlpha)

    Box(
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .scale(scale)
            .alpha(if (enabled) 1f else 0.5f)
            .shadow(
                elevation = glowElevation,
                shape = shape,
                clip = false,
                ambientColor = glow,
                spotColor = glow
            )
            .clip(shape)
            .background(variant.containerColor, shape)
            .then(
                if (variant == GlowingButtonVariant.Secondary) {
                    Modifier.border(2.dp, variant.borderColor, shape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = active,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = variant.contentColor
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = variant.contentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = AppTypography.Button.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = variant.contentColor,
                    maxLines = 1
                )
            }
        }
    }
}
