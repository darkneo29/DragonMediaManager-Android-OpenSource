package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.ComponentSize
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.cardPressEffect

/**
 * Dense 2:3 poster tile for library grids (iOS `MoviePosterTile` / `TVShowPosterTile`).
 *
 * @param title Title shown under the poster (1 line)
 * @param subtitle Secondary line, e.g. year or "2019 · 3 seasons" (use "TBA" when unknown)
 * @param posterUrl Poster image URL (null shows a placeholder icon)
 * @param status Library status rendered as a capsule top-left; drives the progress bar and dimming
 * @param modifier Modifier (tile fills the width it is given)
 * @param selected Draws a 2dp purple outline around the poster (keyboard/list-detail selection)
 * @param selectionMode When true, shows a selection checkmark circle top-right (bulk actions)
 * @param isChecked Checked state of the selection checkmark
 * @param placeholderIcon Icon used when there is no poster
 * @param onLongClick Optional long-press (e.g. enter bulk selection)
 * @param onClick Tap callback
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterTile(
    title: String,
    subtitle: String?,
    posterUrl: String?,
    status: PosterStatus?,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    isChecked: Boolean = false,
    placeholderIcon: ImageVector = Icons.Default.Movie,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val posterShape = RoundedCornerShape(Radius.sm)
    val density = LocalDensity.current
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = with(density) { 120.dp.roundToPx() },
        heightPx = with(density) { 180.dp.roundToPx() }
    )
    val interactionSource = remember { MutableInteractionSource() }
    val a11yLabel = listOfNotNull(title, subtitle?.takeIf { it != "TBA" }).joinToString(", ")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else {
                    Modifier.cardPressEffect(onClick = onClick)
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = a11yLabel
                status?.let { stateDescription = it.accessibilityDescription }
                role = Role.Button
                if (selectionMode) this.selected = isChecked
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .then(
                    if (selected) Modifier.border(2.dp, Primary, posterShape) else Modifier
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (status?.isDimmed == true) 0.55f else 1f)
                    .clip(posterShape)
                    .background(CardBackground)
            ) {
                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = placeholderIcon,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(ComponentSize.IconLarge)
                    )
                }

                status?.progressPercent?.let { percent ->
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.xs, vertical = Spacing.xs)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50)),
                        color = Secondary,
                        trackColor = TextPrimary.copy(alpha = 0.25f),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {}
                    )
                }

                if (status != null) {
                    PosterStatusCapsule(
                        status = status,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
            }

            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isChecked) Primary else PosterCheckBackground)
                        .border(1.5.dp, if (isChecked) Primary else TextPrimary.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (isChecked) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xxs))

        Text(
            text = title,
            style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = AppTypography.Caption.copy(fontSize = AppTypography.Caption.fontSize * 0.92f),
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private val PosterCheckBackground = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)

/** Circular selection checkmark used by library cards in bulk selection mode. */
@Composable
fun SelectionCheckmark(isChecked: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (isChecked) Primary else PosterCheckBackground)
            .border(1.5.dp, if (isChecked) Primary else TextPrimary.copy(alpha = 0.8f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isChecked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
