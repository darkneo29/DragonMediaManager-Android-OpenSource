package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary

/**
 * A placeholder view shown when content is empty, not configured, or has an error.
 * Matches iOS: gradient-tinted 120dp icon circle, bold title, muted description and an
 * optional full-width [GlowingButton] action.
 *
 * @param icon The icon to display
 * @param title The main title text
 * @param modifier Modifier for the view
 * @param subtitle Optional subtitle/description
 * @param actionText Optional button text (shown with [onAction])
 * @param onAction Callback when button is clicked
 * @param actionIcon Optional leading icon for the action button
 * @param actionVariant Button variant for the action
 */
@Composable
fun PlaceholderView(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    actionIcon: ImageVector? = null,
    actionVariant: GlowingButtonVariant = GlowingButtonVariant.Primary
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .padding(Spacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(PlaceholderCircleSize)
                    .shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        ambientColor = Primary.copy(alpha = 0.3f),
                        spotColor = Primary.copy(alpha = 0.3f)
                    )
                    .clip(CircleShape)
                    .background(AppGradients.heroTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier
                        .size(PlaceholderIconSize)
                        .gradientTint(AppGradients.hero)
                )
            }

            Spacer(modifier = Modifier.height(Spacing.lg))

            Text(
                text = title,
                style = AppTypography.Title2.copy(fontSize = 24.sp),
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(Spacing.sm))
                Text(
                    text = subtitle,
                    style = AppTypography.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                    color = TextPrimary.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = Spacing.xl)
                )
            }

            if (actionText != null && onAction != null) {
                Spacer(modifier = Modifier.height(Spacing.lg + Spacing.xs))
                GlowingButton(
                    text = actionText,
                    onClick = onAction,
                    icon = actionIcon,
                    variant = actionVariant,
                    modifier = Modifier.padding(horizontal = Spacing.xxl)
                )
            }
        }
    }
}

private val PlaceholderCircleSize = 120.dp
private val PlaceholderIconSize = 50.dp

/** Paints the drawn content (e.g. an icon) with [brush], keeping its alpha mask. */
fun Modifier.gradientTint(brush: Brush): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(brush = brush, blendMode = BlendMode.SrcAtop)
    }

/**
 * Pre-configured placeholder for "not configured" state.
 */
@Composable
fun NotConfiguredPlaceholder(
    serviceName: String,
    modifier: Modifier = Modifier,
    onConfigureClick: (() -> Unit)? = null
) {
    PlaceholderView(
        icon = Icons.Default.Settings,
        title = "$serviceName is not configured",
        subtitle = "Go to Settings to add your API details",
        actionText = if (onConfigureClick != null) "Open Settings" else null,
        actionIcon = Icons.Default.Settings,
        onAction = onConfigureClick,
        modifier = modifier
    )
}

/**
 * Pre-configured placeholder for empty state.
 */
@Composable
fun EmptyPlaceholder(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Inbox
) {
    PlaceholderView(
        icon = icon,
        title = message,
        modifier = modifier
    )
}

/**
 * Pre-configured placeholder for error state.
 */
@Composable
fun ErrorPlaceholder(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    PlaceholderView(
        icon = Icons.Default.Error,
        title = "Something went wrong",
        subtitle = message,
        actionText = if (onRetry != null) "Retry" else null,
        actionIcon = Icons.Default.Refresh,
        onAction = onRetry,
        modifier = modifier
    )
}

/**
 * Pre-configured placeholder for offline/network error state.
 */
@Composable
fun OfflinePlaceholder(
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    PlaceholderView(
        icon = Icons.Default.CloudOff,
        title = "No connection",
        subtitle = "Check your network and try again",
        actionText = if (onRetry != null) "Retry" else null,
        actionIcon = Icons.Default.Refresh,
        onAction = onRetry,
        modifier = modifier
    )
}
