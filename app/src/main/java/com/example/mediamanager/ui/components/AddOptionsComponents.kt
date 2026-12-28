package com.example.mediamanager.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.addmedia.AddBehaviorPreset
import com.example.mediamanager.ui.addmedia.AddOptionChoice
import com.example.mediamanager.ui.addmedia.AddOptionChoices
import com.example.mediamanager.ui.addmedia.AddOptionsState
import com.example.mediamanager.ui.addmedia.MovieAddOptions
import com.example.mediamanager.ui.addmedia.SeriesAddOptions
import com.example.mediamanager.ui.addmedia.folderName
import com.example.mediamanager.ui.addmedia.tagSummary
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
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Option rows (iOS card rows: label left, cyan menu value right)
// ---------------------------------------------------------------------------------------------

@Composable
fun AddOptionCard(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun AddOptionPickerRow(
    title: String,
    selectedLabel: String,
    choices: List<AddOptionChoice>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    unavailable: Boolean = false,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    AddOptionCard(modifier) {
        Text(title, style = AppTypography.Subheadline, color = TextPrimary, modifier = Modifier.weight(1f))
        when {
            isLoading -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Secondary
            )
            unavailable -> Text("Unavailable", style = AppTypography.Subheadline, color = TextMuted)
            else -> Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(Radius.sm))
                        .clickable(enabled = enabled) { expanded = true }
                        .padding(horizontal = Spacing.xs, vertical = Spacing.xxs)
                        .semantics { contentDescription = "$title: $selectedLabel" },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedLabel,
                        style = AppTypography.Subheadline,
                        color = if (enabled) Secondary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp)
                    )
                    Icon(
                        Icons.Default.UnfoldMore,
                        contentDescription = null,
                        tint = if (enabled) Secondary else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
                AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    choices.forEach { choice ->
                        DropdownMenuItem(
                            text = { Text(choice.label) },
                            trailingIcon = {
                                if (choice.label == selectedLabel) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Secondary)
                                }
                            },
                            onClick = {
                                expanded = false
                                onSelect(choice.value)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddOptionToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true
) {
    AddOptionCard(modifier) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AppTypography.Subheadline, color = TextPrimary)
            subtitle?.let { Text(it, style = AppTypography.Caption, color = TextMuted) }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = Primary, checkedThumbColor = Color.White)
        )
    }
}

@Composable
fun AddTagSelectionRow(
    tags: List<MediaTag>,
    selectedTagIds: Set<Int>,
    onSelectionChange: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    AddOptionCard(modifier) {
        Text("Tags", style = AppTypography.Subheadline, color = TextPrimary, modifier = Modifier.weight(1f))
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(Radius.sm))
                    .clickable { expanded = true }
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xxs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
            ) {
                Text(
                    text = tagSummary(selectedTagIds, tags),
                    style = AppTypography.Subheadline,
                    color = Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 200.dp)
                )
                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = Secondary, modifier = Modifier.size(16.dp))
            }
            AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                tags.forEach { tag ->
                    val selected = tag.id in selectedTagIds
                    DropdownMenuItem(
                        text = { Text(tag.label) },
                        trailingIcon = {
                            if (selected) Icon(Icons.Default.Check, contentDescription = null, tint = Secondary)
                        },
                        onClick = {
                            onSelectionChange(if (selected) selectedTagIds - tag.id else selectedTagIds + tag.id)
                        }
                    )
                }
                if (selectedTagIds.isNotEmpty()) {
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Clear Tags") },
                        onClick = {
                            onSelectionChange(emptySet())
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Full option forms
// ---------------------------------------------------------------------------------------------

@Composable
fun MovieAddOptionsForm(
    state: AddOptionsState<MovieAddOptions>,
    onChange: ((MovieAddOptions) -> MovieAddOptions) -> Unit,
    modifier: Modifier = Modifier,
    searchTitle: String = "Search for Movie",
    searchSubtitle: String? = "Start searching when movie is added"
) {
    val options = state.options
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        AddOptionPickerRow(
            title = "Quality Profile",
            selectedLabel = state.qualityProfiles.firstOrNull { it.id == options.qualityProfileId }?.name ?: "Select…",
            choices = state.qualityProfiles.map { AddOptionChoice(it.id.toString(), it.name) },
            onSelect = { value -> onChange { it.copy(qualityProfileId = value.toIntOrNull()) } },
            isLoading = state.isLoading,
            unavailable = state.qualityProfiles.isEmpty()
        )
        AddOptionPickerRow(
            title = "Root Folder",
            selectedLabel = options.rootFolderPath.takeIf { it.isNotBlank() }?.folderName() ?: "Select…",
            choices = state.rootFolders.map { AddOptionChoice(it.path, it.folderName()) },
            onSelect = { value -> onChange { it.copy(rootFolderPath = value) } },
            isLoading = state.isLoading,
            unavailable = state.rootFolders.isEmpty()
        )
        AddOptionPickerRow(
            title = "Minimum Availability",
            selectedLabel = AddOptionChoices.label(AddOptionChoices.minimumAvailability, options.minimumAvailability),
            choices = AddOptionChoices.minimumAvailability,
            onSelect = { value -> onChange { it.copy(minimumAvailability = value) } },
            enabled = !state.isLoading
        )
        if (state.tags.isNotEmpty()) {
            AddTagSelectionRow(
                tags = state.tags,
                selectedTagIds = options.tagIds,
                onSelectionChange = { ids -> onChange { it.copy(tagIds = ids) } }
            )
        }
        AddOptionPickerRow(
            title = "Monitor",
            selectedLabel = AddOptionChoices.label(AddOptionChoices.movieMonitor, options.monitorMode),
            choices = AddOptionChoices.movieMonitor,
            onSelect = { value -> onChange { it.copy(monitorMode = value) } }
        )
        AddOptionToggleRow(
            title = searchTitle,
            subtitle = searchSubtitle,
            checked = options.searchForMovie,
            onCheckedChange = { checked -> onChange { it.copy(searchForMovie = checked) } }
        )
    }
}

@Composable
fun SeriesAddOptionsForm(
    state: AddOptionsState<SeriesAddOptions>,
    onChange: ((SeriesAddOptions) -> SeriesAddOptions) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = state.options
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        AddOptionPickerRow(
            title = "Quality Profile",
            selectedLabel = state.qualityProfiles.firstOrNull { it.id == options.qualityProfileId }?.name ?: "Select…",
            choices = state.qualityProfiles.map { AddOptionChoice(it.id.toString(), it.name) },
            onSelect = { value -> onChange { it.copy(qualityProfileId = value.toIntOrNull()) } },
            isLoading = state.isLoading,
            unavailable = state.qualityProfiles.isEmpty()
        )
        AddOptionPickerRow(
            title = "Root Folder",
            selectedLabel = options.rootFolderPath.takeIf { it.isNotBlank() }?.folderName() ?: "Select…",
            choices = state.rootFolders.map { AddOptionChoice(it.path, it.folderName()) },
            onSelect = { value -> onChange { it.copy(rootFolderPath = value) } },
            isLoading = state.isLoading,
            unavailable = state.rootFolders.isEmpty()
        )
        AddOptionPickerRow(
            title = "Series Type",
            selectedLabel = AddOptionChoices.label(AddOptionChoices.seriesType, options.seriesType),
            choices = AddOptionChoices.seriesType,
            onSelect = { value -> onChange { it.copy(seriesType = value) } }
        )
        AddOptionPickerRow(
            title = "Monitor",
            selectedLabel = AddOptionChoices.label(AddOptionChoices.seriesMonitor, options.monitorMode),
            choices = AddOptionChoices.seriesMonitor,
            onSelect = { value -> onChange { it.copy(monitorMode = value) } }
        )
        AddOptionPickerRow(
            title = "New Episodes",
            selectedLabel = AddOptionChoices.label(AddOptionChoices.newEpisodes, options.monitorNewItems),
            choices = AddOptionChoices.newEpisodes,
            onSelect = { value -> onChange { it.copy(monitorNewItems = value) } }
        )
        if (state.tags.isNotEmpty()) {
            AddTagSelectionRow(
                tags = state.tags,
                selectedTagIds = options.tagIds,
                onSelectionChange = { ids -> onChange { it.copy(tagIds = ids) } }
            )
        }
        AddOptionToggleRow(
            title = "Monitored",
            subtitle = "Let Sonarr manage this series after adding",
            checked = options.monitored,
            onCheckedChange = { checked -> onChange { it.copy(monitored = checked) } }
        )
        AddOptionToggleRow(
            title = "Season Folders",
            subtitle = "Organize episodes into season folders",
            checked = options.seasonFolder,
            onCheckedChange = { checked -> onChange { it.copy(seasonFolder = checked) } }
        )
        AddOptionToggleRow(
            title = "Search for Episodes",
            subtitle = "Start searching when series is added",
            checked = options.searchForMissingEpisodes,
            onCheckedChange = { checked -> onChange { it.copy(searchForMissingEpisodes = checked) } }
        )
        AddOptionToggleRow(
            title = "Search Cutoff Unmet",
            subtitle = "Also search monitored episodes below cutoff",
            checked = options.searchForCutoffUnmetEpisodes,
            onCheckedChange = { checked -> onChange { it.copy(searchForCutoffUnmetEpisodes = checked) } }
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Disclosure header + preset menu
// ---------------------------------------------------------------------------------------------

/** A preset entry shown in the wand menu. */
data class AddPresetAction(val title: String, val onClick: () -> Unit)

fun moviePresetActions(apply: (AddBehaviorPreset) -> Unit): List<AddPresetAction> =
    AddBehaviorPreset.entries.map { preset -> AddPresetAction(preset.title) { apply(preset) } }

fun seriesPresetActions(apply: (AddBehaviorPreset) -> Unit, applyFuture: () -> Unit): List<AddPresetAction> =
    moviePresetActions(apply) + AddPresetAction("Future Episodes", applyFuture)

/** Collapsible "Add Options" header with one-line summary and a preset (wand) menu. */
@Composable
fun AddOptionsDisclosure(
    summary: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    presets: List<AddPresetAction>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.md))
                .background(CardBackground)
                .padding(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.sm))
                    .clickable(onClick = onToggle)
                    .padding(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, tint = Secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add Options", style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
                    Text(summary, style = AppTypography.Caption, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse add options" else "Expand add options",
                    tint = TextMuted
                )
            }
            PresetMenuButton(presets)
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            content()
        }
    }
}

@Composable
fun PresetMenuButton(presets: List<AddPresetAction>, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            modifier = Modifier
                .padding(start = Spacing.xxs)
                .size(36.dp)
                .clip(CircleShape)
                .background(Primary.copy(alpha = 0.12f))
                .clickable { expanded = true }
                .semantics { contentDescription = "Add preset" },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Secondary, modifier = Modifier.size(20.dp))
        }
        AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            presets.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(preset.title) },
                    onClick = {
                        expanded = false
                        preset.onClick()
                    }
                )
            }
        }
    }
}

/** Text-button flavour of the preset menu ("Apply Preset"), used on the Add Defaults screen. */
@Composable
fun ApplyPresetButton(presets: List<AddPresetAction>, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { expanded = true }) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = Secondary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.xs))
            Text("Apply Preset", color = Secondary)
        }
        AdaptiveDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            presets.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(preset.title) },
                    onClick = {
                        expanded = false
                        preset.onClick()
                    }
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Failure / warning banners (iOS AddOptionsFailureView)
// ---------------------------------------------------------------------------------------------

@Composable
fun AddOptionsFailureBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Error
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(color.copy(alpha = 0.1f))
            .padding(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(message, style = AppTypography.Caption, color = color, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) {
            Text("Retry", color = Secondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AddErrorMessage(message: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(Error.copy(alpha = 0.1f))
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Error, modifier = Modifier.size(18.dp))
        Text(message, style = AppTypography.Caption, color = Error)
    }
}

// ---------------------------------------------------------------------------------------------
// Trailer button
// ---------------------------------------------------------------------------------------------

/** Red "Watch Trailer" button (iOS `SearchTrailerButton`). */
@Composable
fun SearchTrailerButton(
    isLoading: Boolean,
    isUnavailable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val enabled = !isLoading && !isUnavailable
    Row(
        modifier = modifier
            .height(34.dp)
            .widthIn(min = 126.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(if (isUnavailable) DividerColor else Color.Red.copy(alpha = 0.9f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs, Alignment.CenterHorizontally)
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = Color.White)
        } else {
            Icon(
                if (isUnavailable) Icons.Default.Cancel else Icons.Default.PlayCircle,
                contentDescription = null,
                tint = if (isUnavailable) TextMuted else Color.White,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = if (isUnavailable) "No Trailer" else "Watch Trailer",
            style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
            color = if (isUnavailable) TextMuted else Color.White
        )
    }
}

/**
 * Self-contained trailer button: resolves the URL lazily via [fetchTrailerUrl] on first tap,
 * then opens it; shows "No Trailer" when none exists.
 */
@Composable
fun LazyTrailerButton(
    fetchTrailerUrl: suspend () -> String?,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    SearchTrailerButton(
        isLoading = loading,
        isUnavailable = unavailable,
        modifier = modifier,
        onClick = {
            url?.let {
                runCatching { uriHandler.openUri(it) }
                return@SearchTrailerButton
            }
            loading = true
            scope.launch {
                val resolved = fetchTrailerUrl()
                loading = false
                if (resolved == null) {
                    unavailable = true
                } else {
                    url = resolved
                    runCatching { uriHandler.openUri(resolved) }
                }
            }
        }
    )
}

// ---------------------------------------------------------------------------------------------
// Search result rows
// ---------------------------------------------------------------------------------------------

/** Search result card shared by the movie and TV add screens (iOS `SearchResultCard`). */
@Composable
fun AddSearchResultCard(
    title: String,
    posterUrl: String?,
    metaParts: List<String>,
    overview: String?,
    isInLibrary: Boolean,
    isAdding: Boolean,
    isAddEnabled: Boolean,
    onAdd: () -> Unit,
    fetchTrailerUrl: (suspend () -> String?)?,
    modifier: Modifier = Modifier,
    rating: Double? = null,
    onOpenLibraryItem: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(Radius.md)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, DividerColor, shape)
            .padding(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PosterThumb(posterUrl = posterUrl, width = 60, height = 90)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(
                    title,
                    style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                MetaLine(metaParts = metaParts, rating = rating)
                overview?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = AppTypography.Caption, color = TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (fetchTrailerUrl != null) LazyTrailerButton(fetchTrailerUrl)
            Spacer(Modifier.weight(1f))
            if (isInLibrary) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .widthIn(min = 86.dp)
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(Success.copy(alpha = 0.15f))
                        .then(if (onOpenLibraryItem != null) Modifier.clickable(onClick = onOpenLibraryItem) else Modifier)
                        .padding(horizontal = Spacing.sm),
                    contentAlignment = Alignment.Center
                ) {
                    Text("In Library", style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium), color = Success)
                }
            } else {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .width(76.dp)
                        .alpha(if (!isAddEnabled && !isAdding) 0.55f else 1f)
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(Primary)
                        .clickable(enabled = isAddEnabled && !isAdding, onClick = onAdd)
                        .semantics { contentDescription = "Add $title" },
                    contentAlignment = Alignment.Center
                ) {
                    if (isAdding) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Add", style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaLine(metaParts: List<String>, rating: Double?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        metaParts.forEachIndexed { index, part ->
            if (index > 0) Text("•", style = AppTypography.Caption, color = TextMuted)
            Text(
                part,
                style = AppTypography.Caption.copy(fontWeight = if (index == 0) FontWeight.Medium else FontWeight.Normal),
                color = if (index == 0) Secondary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (rating != null && rating > 0) {
            if (metaParts.isNotEmpty()) Text("•", style = AppTypography.Caption, color = TextMuted)
            Text("★ ${String.format(java.util.Locale.US, "%.1f", rating)}", style = AppTypography.Caption, color = Warning)
        }
    }
}

@Composable
fun PosterThumb(posterUrl: String?, width: Int, height: Int, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val widthPx = with(density) { width.dp.roundToPx() }
    val heightPx = with(density) { height.dp.roundToPx() }
    val request = rememberPosterImageRequest(url = posterUrl, widthPx = widthPx, heightPx = heightPx)
    Box(
        modifier = modifier
            .size(width.dp, height.dp)
            .clip(RoundedCornerShape(Radius.sm))
            .background(Background),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(width.dp, height.dp))
        } else {
            Icon(Icons.Default.Movie, contentDescription = null, tint = TextMuted)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Confirmation sheet (iOS AddConfirmationSheet)
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConfirmationSheet(
    title: String,
    year: Int?,
    posterUrl: String?,
    destination: String,
    optionsSummary: String,
    onConfirm: () -> Unit,
    onReviewOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Background) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.lg)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Text("Confirm Add", style = AppTypography.Headline, color = TextPrimary)
            PosterThumb(posterUrl = posterUrl, width = 120, height = 180)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(title, style = AppTypography.Title2, color = TextPrimary, textAlign = TextAlign.Center)
                year?.takeIf { it > 0 }?.let { Text(it.toString(), style = AppTypography.Subheadline, color = Secondary) }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.md))
                    .background(CardBackground)
                    .padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
            ) {
                Text(
                    "ADDING TO ${destination.uppercase()}",
                    style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                    color = TextMuted
                )
                Text(optionsSummary, style = AppTypography.Body, color = TextSecondary)
            }
            GlowingButton(
                text = "Add to $destination",
                icon = Icons.Default.AddCircle,
                onClick = onConfirm
            )
            TextButton(onClick = onReviewOptions) {
                Text("Review Options", color = Secondary, style = AppTypography.Body)
            }
        }
    }
}
