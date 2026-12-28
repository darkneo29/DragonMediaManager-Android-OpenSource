package com.example.mediamanager.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.mediamanager.ui.components.PosterStatus
import com.example.mediamanager.ui.components.PosterStatusCapsule
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * iOS detail header: a 220dp backdrop fading into the background with the 110x165 poster
 * overlapping its bottom edge, next to the title, metadata line, status badge and monitored label.
 */
@Composable
fun MediaDetailHeader(
    title: String,
    metadataLine: String,
    backdropUrl: String?,
    posterUrl: String?,
    status: PosterStatus,
    monitored: Boolean,
    modifier: Modifier = Modifier,
    network: String? = null,
    placeholderIcon: ImageVector = Icons.Default.Movie
) {
    val density = LocalDensity.current
    val posterRequest = rememberPosterImageRequest(
        url = posterUrl,
        widthPx = with(density) { 110.dp.roundToPx() },
        heightPx = with(density) { 165.dp.roundToPx() }
    )
    Column(modifier = modifier.fillMaxWidth().padding(bottom = Spacing.xs)) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .semantics { }
        ) {
            val backdrop = backdropUrl ?: posterUrl
            val backdropRequest = rememberPosterImageRequest(
                url = backdrop,
                widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1),
                heightPx = with(density) { 220.dp.roundToPx() }
            )
            if (backdropRequest != null) {
                AsyncImage(
                    model = backdropRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize().background(AppGradients.heroTint))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Background.copy(alpha = 0.65f), Background)
                        )
                    )
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md)
                .pullUp(96.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            val posterShape = RoundedCornerShape(Radius.md)
            Box(
                modifier = Modifier
                    .size(width = 110.dp, height = 165.dp)
                    .shadow(12.dp, posterShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(posterShape)
                    .background(CardBackground)
                    .border(1.dp, TextPrimary.copy(alpha = 0.12f), posterShape),
                contentAlignment = Alignment.Center
            ) {
                if (posterRequest != null) {
                    AsyncImage(
                        model = posterRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(placeholderIcon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(40.dp))
                }
            }

            DetailTitleBlock(
                title = title,
                metadataLine = metadataLine,
                status = status,
                monitored = monitored,
                network = network,
                modifier = Modifier.weight(1f).padding(bottom = Spacing.xxs)
            )
        }
    }
}

/** Title, metadata, network, status capsule and monitored label (used beside posters). */
@Composable
fun DetailTitleBlock(
    title: String,
    metadataLine: String,
    status: PosterStatus,
    monitored: Boolean,
    modifier: Modifier = Modifier,
    network: String? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            text = title,
            style = AppTypography.Title2,
            color = TextPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = metadataLine,
            style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
            color = TextSecondary
        )
        if (!network.isNullOrBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Tv, contentDescription = null, tint = Secondary, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(Spacing.xxs))
                Text(
                    network,
                    style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
                    color = Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            PosterStatusCapsule(status = status)
            val tint = if (monitored) Primary else TextMuted
            Icon(
                imageVector = if (monitored) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (monitored) "Monitored" else "Not Monitored",
                style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
                color = tint
            )
        }
    }
}

/** Moves content up by [amount] and shrinks its measured height so following content follows it. */
private fun Modifier.pullUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = amount.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) {
        placeable.place(0, -shift)
    }
}

/** Search (purple, primary) + Trailer (secondary) capsules. */
@Composable
fun DetailActionCapsules(
    isSearching: Boolean,
    onSearch: () -> Unit,
    isLoadingTrailer: Boolean,
    onTrailer: () -> Unit,
    modifier: Modifier = Modifier,
    searchHint: String = "Search"
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(Primary)
                .clickable(enabled = !isSearching, onClick = onSearch)
                .semantics { contentDescription = searchHint }
                .padding(vertical = Spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSearching) {
                CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Spacing.xs))
            Text(
                if (isSearching) "Searching…" else "Search",
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(CircleShape)
                .background(CardBackground)
                .border(1.dp, DividerColor, CircleShape)
                .clickable(enabled = !isLoadingTrailer, onClick = onTrailer)
                .padding(vertical = Spacing.sm),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoadingTrailer) {
                CircularProgressIndicator(Modifier.size(16.dp), color = TextPrimary, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Error, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Spacing.xs))
            Text(
                "Trailer",
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
        }
    }
}

/** Section title with the purple → cyan accent bar (iOS `SectionTitle`). */
@Composable
fun DetailSectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(width = 3.dp, height = 20.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppGradients.heroHorizontal)
        )
        Spacer(Modifier.width(Spacing.xs))
        Text(text, style = AppTypography.Headline, color = TextPrimary, modifier = Modifier.semantics { heading() })
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            trailing()
        }
    }
}

/** Section with title and spaced content. */
@Composable
fun DetailSection(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        DetailSectionTitle(title, trailing = trailing)
        Spacer(Modifier.height(Spacing.xxs))
        content()
    }
}

/** Label/value row on a card background (iOS `ManagementInfoRow`). */
@Composable
fun ManagementInfoRow(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .padding(Spacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(icon, contentDescription = null, tint = Secondary, modifier = Modifier.size(18.dp).width(22.dp))
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f)) {
            Text(label, style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = TextMuted)
            Text(value, style = AppTypography.Subheadline, color = TextSecondary)
        }
    }
}

/** Cyan tinted quality capsule. */
@Composable
fun QualityPill(text: String) {
    Text(
        text = text.ifBlank { "Unknown" },
        style = AppTypography.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
        color = Secondary,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .background(Secondary.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/** Neutral codec chip. */
@Composable
fun CodecPill(text: String) {
    Text(
        text = text,
        style = AppTypography.Caption.copy(fontSize = 11.sp),
        color = TextSecondary,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Surface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

/** Data shown by [MediaFileCard] for a movie or episode file. */
data class MediaFileCardInfo(
    val id: Int,
    val fileName: String,
    val qualityName: String,
    val videoCodec: String,
    val audioCodec: String,
    val resolution: String,
    val sizeText: String,
    val releaseGroup: String,
    val path: String,
    val runTime: String,
    val audioLanguages: String,
    val subtitles: String,
    val dateAdded: String,
    val seasonNumber: Int? = null
)

/** File card with quality/codec pills and a "..." button opening file management. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaFileCard(info: MediaFileCardInfo, onManage: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, Success.copy(alpha = 0.3f), shape)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    info.fileName,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xxs), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    QualityPill(info.qualityName)
                    if (info.videoCodec.isNotBlank()) CodecPill(info.videoCodec)
                    if (info.audioCodec.isNotBlank()) CodecPill(info.audioCodec)
                    if (info.resolution.isNotBlank()) CodecPill(info.resolution)
                }
            }
            Spacer(Modifier.width(Spacing.xs))
            IconButton(
                onClick = onManage,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(Radius.sm))
                    .background(Surface)
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "Manage file ${info.fileName}", tint = Primary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (info.seasonNumber != null) {
                InspectorIconText(Icons.Default.Tv, "Season ${info.seasonNumber}", tint = Secondary)
                Text("  •  ", style = AppTypography.Caption, color = TextMuted)
            }
            InspectorIconText(Icons.Default.Description, info.sizeText, tint = Success)
            Spacer(Modifier.weight(1f))
            if (info.releaseGroup.isNotBlank()) InspectorIconText(Icons.Default.Group, info.releaseGroup)
        }
        if (info.path.isNotBlank()) InspectorIconText(Icons.Default.Folder, info.path, maxLines = 2)
        val dateText = formatFileDate(info.dateAdded)
        if (info.runTime.isNotBlank() || dateText != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (info.runTime.isNotBlank()) InspectorIconText(Icons.Default.Schedule, info.runTime)
                if (dateText != null) InspectorIconText(Icons.Default.CalendarMonth, dateText)
            }
        }
        if (info.audioLanguages.isNotBlank()) InspectorIconText(Icons.Default.Language, info.audioLanguages)
        if (info.subtitles.isNotBlank()) InspectorIconText(Icons.Default.Subtitles, info.subtitles)
    }
}

@Composable
private fun InspectorIconText(icon: ImageVector, text: String, tint: Color = TextMuted, maxLines: Int = 1) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp).offset(y = 2.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = AppTypography.Caption.copy(fontSize = 11.sp),
            color = if (tint == TextMuted) TextMuted else TextSecondary,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val FILE_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

internal fun formatFileDate(value: String): String? {
    if (value.isBlank()) return null
    return runCatching { OffsetDateTime.parse(value).toLocalDate().format(FILE_DATE_FORMATTER) }
        .recoverCatching { LocalDate.parse(value.take(10)).format(FILE_DATE_FORMATTER) }
        .getOrNull()
}

/** Empty files state with Search and Manual Search actions (iOS `NoFileCard`). */
@Composable
fun NoFileCard(
    message: String,
    isSearching: Boolean,
    onSearch: () -> Unit,
    onManualSearch: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, Warning.copy(alpha = 0.3f), shape)
            .padding(Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(Icons.Outlined.FindInPage, contentDescription = null, tint = TextMuted, modifier = Modifier.size(32.dp))
        Text(message, style = AppTypography.Body, color = TextSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(Radius.md))
                .background(Primary)
                .clickable(enabled = !isSearching, onClick = onSearch)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSearching) {
                CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Icon(Icons.Default.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(Spacing.xs))
            Text(
                if (isSearching) "Searching..." else "Search for File",
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
        }
        if (onManualSearch != null) {
            TextButton(onClick = onManualSearch) {
                Text("Manual Search", color = Secondary, style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium))
            }
        }
    }
}

/** Secondary cyan "Manual Search" row button. */
@Composable
fun ManualSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(Secondary.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.FindInPage, contentDescription = null, tint = Secondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text("Manual Search", color = Secondary, style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium))
    }
}

/** Follow in Release Radar (cyan) / Edit (purple) / Remove (red) buttons. */
@Composable
fun DetailPrimaryButtons(
    isFollowing: Boolean,
    onToggleFollow: () -> Unit,
    editLabel: String,
    onEdit: () -> Unit,
    removeLabel: String,
    onRemove: () -> Unit,
    isRemoving: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SolidActionButton(
            text = if (isFollowing) "Following in Release Radar" else "Follow in Release Radar",
            icon = if (isFollowing) Icons.Default.Star else Icons.Default.StarBorder,
            color = Secondary,
            onClick = onToggleFollow
        )
        SolidActionButton(text = editLabel, icon = Icons.Default.Edit, color = Primary, onClick = onEdit)
        SolidActionButton(
            text = removeLabel,
            icon = Icons.Default.Delete,
            color = Error,
            onClick = onRemove,
            enabled = !isRemoving
        )
    }
}

@Composable
private fun SolidActionButton(text: String, icon: ImageVector, color: Color, onClick: () -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(if (enabled) color else color.copy(alpha = 0.6f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = Spacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Spacing.xs))
        Text(text, style = AppTypography.Headline, color = Color.White)
    }
}

/**
 * Four-option remove confirmation (iOS confirmation dialog): keep/delete files and optionally
 * exclude the title from import lists.
 */
@Composable
fun RemoveMediaDialog(
    title: String,
    serviceName: String,
    onDismiss: () -> Unit,
    onConfirm: (deleteFiles: Boolean, addImportExclusion: Boolean) -> Unit
) {
    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text("Remove $title?", style = AppTypography.Title2, color = TextPrimary) },
        text = {
            Text(
                "Choose whether to keep files on disk or delete them. Exclude prevents import lists from adding this title again.",
                style = AppTypography.Body,
                color = TextSecondary
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                listOf(
                    Triple("Remove from $serviceName Only", false, false),
                    Triple("Remove and Delete Files", true, false),
                    Triple("Remove, Keep Files, and Exclude", false, true),
                    Triple("Remove, Delete Files, and Exclude", true, true)
                ).forEach { (label, deleteFiles, exclude) ->
                    TextButton(onClick = { onConfirm(deleteFiles, exclude) }) {
                        Text(label, color = Error, style = AppTypography.Button)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary, style = AppTypography.Button) }
        }
    )
}

/** Inline notice used when edit options could not be loaded. */
@Composable
fun EditOptionsUnavailableNotice(message: String?, onRetry: () -> Unit, isLoading: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Text(
            message ?: "Quality profiles and root folders could not be loaded.",
            style = AppTypography.Caption,
            color = Warning
        )
        TextButton(onClick = onRetry, enabled = !isLoading) {
            if (isLoading) {
                CircularProgressIndicator(Modifier.size(14.dp), color = Primary, strokeWidth = 2.dp)
                Spacer(Modifier.width(Spacing.xs))
            }
            Text("Retry Loading Options", color = Primary)
        }
    }
}
