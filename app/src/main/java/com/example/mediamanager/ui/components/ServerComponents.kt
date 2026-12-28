package com.example.mediamanager.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.domain.model.ContainerIconKind
import com.example.mediamanager.domain.model.DiskTemperatureLevel
import com.example.mediamanager.domain.model.ServerMetric
import com.example.mediamanager.domain.model.StorageWarningLevel
import com.example.mediamanager.domain.model.UnraidAccess
import com.example.mediamanager.domain.model.UnraidArrayState
import com.example.mediamanager.domain.model.UnraidCapabilities
import com.example.mediamanager.domain.model.UnraidCapacity
import com.example.mediamanager.domain.model.UnraidContainerState
import com.example.mediamanager.domain.model.UnraidDiskInfo
import com.example.mediamanager.domain.model.UnraidDiskStatus
import com.example.mediamanager.domain.model.UnraidDiskType
import com.example.mediamanager.domain.model.UnraidDockerContainer
import com.example.mediamanager.domain.model.UnraidMetrics
import com.example.mediamanager.domain.model.UnraidParityCheck
import com.example.mediamanager.domain.model.UnraidServerInfo
import com.example.mediamanager.domain.model.UnraidStorage
import com.example.mediamanager.domain.model.UnraidVm
import com.example.mediamanager.domain.model.UnraidVmState
import com.example.mediamanager.domain.model.VmIconKind
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Info
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextDisabled
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.util.LocalIsTvDevice
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// Server / Unraid components matching the iOS Components (SystemStatusCard, StorageOverviewCard,
// DiskCard, VMCard, DockerContainerCard, UnraidSectionViews).

private val Caption2 = AppTypography.Caption.copy(fontSize = 11.sp)
private val CaptionSemibold = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold)

private val clockTimeFormatters = ConcurrentHashMap<Pair<FormatStyle, Locale>, DateTimeFormatter>()

internal fun formatClockTime(millis: Long, withSeconds: Boolean): String {
    val style = if (withSeconds) FormatStyle.MEDIUM else FormatStyle.SHORT
    val locale = Locale.getDefault()
    val formatter = clockTimeFormatters.computeIfAbsent(style to locale) { (s, loc) ->
        DateTimeFormatter.ofLocalizedTime(s).withLocale(loc)
    }
    return formatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}

/** Plain card used by iOS cards that have a solid divider border or none. */
/** D-pad users must be able to reach read-only cards before the first workload action. */
@Composable
internal fun Modifier.serverFocus(readOnly: Boolean = true): Modifier {
    if (!LocalIsTvDevice.current) return this
    var focused by remember { mutableStateOf(false) }
    return this
        .onFocusChanged { focused = it.isFocused }
        .then(if (focused) Modifier.border(2.dp, Secondary, RoundedCornerShape(Radius.md)) else Modifier)
        .then(if (readOnly) Modifier.focusable() else Modifier)
}

@Composable
private fun ServerCard(
    modifier: Modifier = Modifier,
    gradientBorder: Boolean = false,
    spacing: androidx.compose.ui.unit.Dp = Spacing.sm,
    borderColor: Color? = null,
    cornerRadius: androidx.compose.ui.unit.Dp = Radius.lg,
    padding: androidx.compose.ui.unit.Dp = Spacing.md,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground, shape)
            .then(
                when {
                    gradientBorder -> Modifier.gradientBorder(shape = shape, startAlpha = 0.3f, endAlpha = 0.3f)
                    borderColor != null -> Modifier.border(1.dp, borderColor, shape)
                    else -> Modifier
                }
            )
            .serverFocus()
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) { content() }
}

@Composable
private fun StatusDot(color: Color, size: androidx.compose.ui.unit.Dp = 8.dp) {
    Box(
        modifier = Modifier
            .size(size + 4.dp)
            .background(color.copy(alpha = 0.3f), CircleShape)
            .padding(2.dp)
            .background(color, CircleShape)
    )
}

@Composable
private fun Pill(text: String, color: Color, leading: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), RoundedCornerShape(Radius.pill))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (leading != null) leading() else Box(Modifier.size(6.dp).background(color, CircleShape))
        Text(text, style = Caption2.copy(fontWeight = FontWeight.Medium), color = color)
    }
}

@Composable
private fun ThinProgress(progress: Float, color: Color, height: androidx.compose.ui.unit.Dp = 3.dp) {
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height)),
        color = color,
        trackColor = TextPrimary.copy(alpha = 0.12f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {}
    )
}

// MARK: - Section message

/** "Section: error" with the time the last good value was received. */
@Composable
fun UnraidSectionMessage(title: String, error: String?, updatedAt: Long?, modifier: Modifier = Modifier) {
    if (error == null) return
    Row(modifier = modifier.fillMaxWidth().serverFocus(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Warning, modifier = Modifier.size(14.dp).padding(top = 1.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$title: $error", style = AppTypography.Caption, color = Warning)
            if (updatedAt != null) {
                Text("Last received ${formatClockTime(updatedAt, withSeconds = true)}", style = AppTypography.Caption, color = Warning)
            }
        }
    }
}

// MARK: - System status

@Composable
fun SystemStatusCard(
    systemInfo: UnraidServerInfo,
    arrayState: UnraidArrayState,
    useFahrenheit: Boolean,
    modifier: Modifier = Modifier
) {
    val online = arrayState.isOnline
    val stateColor = if (online) Success else Warning
    ServerCard(modifier = modifier, gradientBorder = true, spacing = Spacing.md) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Default.Dns, contentDescription = null, tint = Primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(Spacing.sm))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    systemInfo.hostname.uppercase(),
                    style = AppTypography.Headline.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    StatusDot(stateColor)
                    Text(if (online) "Online" else arrayState.displayName, style = AppTypography.Caption, color = stateColor)
                }
            }
            Row(
                modifier = Modifier
                    .background(Surface, RoundedCornerShape(Radius.sm))
                    .padding(horizontal = Spacing.xs, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.Schedule, contentDescription = "Uptime", tint = TextMuted, modifier = Modifier.size(10.dp))
                Text(systemInfo.formattedUptime, style = Caption2.copy(fontWeight = FontWeight.Medium), color = TextSecondary)
            }
        }
        Text(
            "Unraid ${systemInfo.version} • ${systemInfo.cpu.model}",
            style = AppTypography.Caption,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val cpu = systemInfo.cpu.usage
            StatMiniCard(
                icon = Icons.Default.DeveloperBoard,
                label = "CPU",
                value = cpu?.let { "${ServerMetric.percentage(it).toInt()}% · ${systemInfo.cpu.cores} cores" } ?: "Unavailable",
                progress = cpu?.let { (it / 100).toFloat() },
                color = Primary
            )
            val memory = systemInfo.memory
            StatMiniCard(
                icon = Icons.Default.Memory,
                label = "RAM",
                value = if (memory.total > 0) "${memory.usagePercentage.toInt()}%" else "Unavailable",
                progress = if (memory.total > 0) (memory.usagePercentage / 100).toFloat() else null,
                color = Secondary
            )
            systemInfo.cpu.temperature?.let { temp ->
                StatMiniCard(
                    icon = Icons.Default.Thermostat,
                    label = "Temp",
                    value = ServerMetric.temperatureText(temp, useFahrenheit),
                    progress = null,
                    color = when {
                        temp < 50 -> Success
                        temp < 70 -> Warning
                        else -> Error
                    }
                )
            }
        }
    }
}

@Composable
private fun RowScope.StatMiniCard(icon: ImageVector, label: String, value: String, progress: Float?, color: Color) {
    Column(
        modifier = Modifier
            .weight(1f)
            .background(Surface, RoundedCornerShape(Radius.sm))
            .padding(vertical = Spacing.sm, horizontal = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Text(label, style = Caption2.copy(fontWeight = FontWeight.Medium), color = TextSecondary)
        }
        Text(value, style = CaptionSemibold, color = TextPrimary)
        if (progress != null) ThinProgress(progress, color)
    }
}

/** Metrics remain visible even when the independent hardware resolver fails. */
@Composable
fun UnraidMetricsCard(metrics: UnraidMetrics, modifier: Modifier = Modifier) {
    ServerCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Default.Speed, contentDescription = null, tint = Secondary, modifier = Modifier.size(20.dp))
            Text("System metrics", style = AppTypography.Headline, color = TextPrimary)
        }
        Text(
            "CPU: ${metrics.cpuPercent?.let { "${ServerMetric.percentage(it).toInt()}%" } ?: "Unavailable"}",
            style = AppTypography.Body,
            color = TextSecondary
        )
        val memory = metrics.memory
        Text(
            if (memory != null && memory.total > 0) "Memory: ${memory.usagePercentage.toInt()}%" else "Memory unavailable",
            style = AppTypography.Body,
            color = TextSecondary
        )
    }
}

// MARK: - Storage

/** Shared by array, cache, and disk displays. Only current readings generate warnings. */
@Composable
fun UnraidCapacityView(
    title: String,
    capacity: UnraidCapacity?,
    warningThresholdPercent: Int,
    modifier: Modifier = Modifier,
    current: Boolean = true,
    compact: Boolean = false
) {
    val level = capacity?.warningLevel(warningThresholdPercent, current)
    val tint = when {
        !current -> TextMuted
        level == StorageWarningLevel.CRITICAL -> Error
        level == StorageWarningLevel.LOW -> Warning
        else -> Secondary
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) Spacing.xxs else Spacing.xs)) {
        if (title.isNotEmpty()) {
            Text(title, style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
        }
        if (capacity != null && capacity.isUsable) {
            ThinProgress((capacity.usagePercentage / 100).toFloat(), tint, height = 4.dp)
            Text(
                "${capacity.formattedUsed} / ${capacity.formattedTotal} used (${capacity.usagePercentage.toInt()}%)",
                style = Caption2,
                color = TextSecondary
            )
            Text("${capacity.formattedFree} free", style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium), color = tint)
            if (!current) {
                Text("Last known usage", style = Caption2, color = TextMuted)
            } else if (level != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
                    Text(
                        if (level == StorageWarningLevel.CRITICAL) "Critically low space" else "Low space",
                        style = Caption2.copy(fontWeight = FontWeight.SemiBold),
                        color = tint
                    )
                }
                if (!compact) {
                    Text(
                        "Downloads and imports using this storage may fail. Free up space or choose another destination.",
                        style = Caption2,
                        color = TextSecondary
                    )
                }
            }
        } else {
            Text("Filesystem usage unavailable", style = Caption2, color = TextMuted)
        }
    }
}

/**
 * Array state, capacity and disk counts. Disk counts come from the independent
 * disk inventory, never the compact storage query.
 */
@Composable
fun StorageOverviewCard(
    storage: UnraidStorage,
    warningThresholdPercent: Int,
    modifier: Modifier = Modifier,
    diskInventory: List<UnraidDiskInfo>? = null,
    readingsCurrent: Boolean = true
) {
    val online = storage.state.isOnline
    val stateColor = if (online) Success else Warning
    ServerCard(modifier = modifier, borderColor = DividerColor, spacing = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Storage", style = AppTypography.Headline, color = TextPrimary, modifier = Modifier.weight(1f))
            if (readingsCurrent) Pill(storage.state.displayName, stateColor)
            else Pill("Last known: ${storage.state.displayName}", TextSecondary)
        }
        UnraidCapacityView(
            title = "Array",
            capacity = storage.capacity,
            warningThresholdPercent = warningThresholdPercent,
            current = readingsCurrent && online
        )
        // Drive health and a completed parity check cannot establish array parity validity.
        // The check (including errors, progress and date) has its own independent section.
        if (diskInventory != null) {
            Row(Modifier.fillMaxWidth()) {
                DiskTypeSummary(Icons.Default.Shield, "Parity", diskInventory.count { it.type == UnraidDiskType.PARITY }, Primary)
                DiskTypeSummary(Icons.Default.Storage, "Data", diskInventory.count { it.type == UnraidDiskType.DATA }, Secondary)
                DiskTypeSummary(Icons.Default.Bolt, "Cache", diskInventory.count { it.type == UnraidDiskType.CACHE }, Warning)
            }
        }
    }
}

@Composable
private fun RowScope.DiskTypeSummary(icon: ImageVector, label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(6.dp))
        Column {
            Text("$count", style = CaptionSemibold, color = TextPrimary)
            Text(label, style = Caption2, color = TextMuted)
        }
    }
}

@Composable
fun UnraidCacheStorageCard(
    disks: List<UnraidDiskInfo>,
    warningThresholdPercent: Int,
    modifier: Modifier = Modifier,
    current: Boolean = true
) {
    ServerCard(modifier = modifier) {
        Text("Cache storage", style = AppTypography.Headline, color = TextPrimary)
        Text(
            "Filesystem readings reported for each cache entry. Shared pool capacity is not added together.",
            style = Caption2,
            color = TextMuted
        )
        disks.filter { it.type == UnraidDiskType.CACHE }.forEach { disk ->
            UnraidCapacityView(disk.name, disk.filesystemCapacity, warningThresholdPercent, current = current)
        }
    }
}

private fun diskIcon(type: UnraidDiskType): ImageVector = when (type) {
    UnraidDiskType.PARITY -> Icons.Default.Shield
    UnraidDiskType.CACHE -> Icons.Default.Bolt
    UnraidDiskType.FLASH -> Icons.Default.Usb
    UnraidDiskType.DATA, UnraidDiskType.UNKNOWN -> Icons.Default.Storage
}

private fun diskTypeColor(type: UnraidDiskType): Color = when (type) {
    UnraidDiskType.PARITY -> Primary
    UnraidDiskType.CACHE -> Warning
    UnraidDiskType.FLASH -> Info
    UnraidDiskType.DATA, UnraidDiskType.UNKNOWN -> Secondary
}

private fun diskStatusColor(status: UnraidDiskStatus): Color = when (status) {
    UnraidDiskStatus.HEALTHY -> Success
    UnraidDiskStatus.WARNING -> Warning
    UnraidDiskStatus.ERROR -> Error
    UnraidDiskStatus.SPUN_DOWN -> TextMuted
    else -> TextDisabled
}

private fun temperatureColor(level: DiskTemperatureLevel): Color = when (level) {
    DiskTemperatureLevel.COOL -> Info
    DiskTemperatureLevel.NORMAL -> Success
    DiskTemperatureLevel.WARM -> Warning
    DiskTemperatureLevel.HOT -> Error
    DiskTemperatureLevel.UNKNOWN -> TextMuted
}

/** Compact grid card: name, device size, temperature, status and filesystem usage. */
@Composable
fun CompactDiskCard(
    disk: UnraidDiskInfo,
    useFahrenheit: Boolean,
    warningThresholdPercent: Int,
    modifier: Modifier = Modifier,
    readingsCurrent: Boolean = true
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(Radius.sm))
            .serverFocus()
            .padding(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(diskIcon(disk.type), contentDescription = null, tint = diskTypeColor(disk.type), modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(Spacing.xxs))
            Text(
                disk.name,
                style = CaptionSemibold,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                Modifier
                    .size(6.dp)
                    .background(diskStatusColor(disk.status), CircleShape)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Device: ${disk.formattedSize}", style = Caption2, color = TextSecondary, modifier = Modifier.weight(1f))
            disk.temperature?.let { temp ->
                Text(
                    ServerMetric.temperatureText(temp.toDouble(), useFahrenheit),
                    style = Caption2.copy(fontWeight = FontWeight.Medium),
                    color = temperatureColor(disk.temperatureLevel)
                )
            }
        }
        if (disk.status != UnraidDiskStatus.HEALTHY) {
            Text(disk.status.displayName, style = Caption2, color = diskStatusColor(disk.status))
        }
        if (disk.type == UnraidDiskType.DATA || disk.type == UnraidDiskType.CACHE) {
            UnraidCapacityView("", disk.filesystemCapacity, warningThresholdPercent, current = readingsCurrent, compact = true)
        }
    }
}

// MARK: - Parity

@Composable
fun UnraidParityCard(parity: UnraidParityCheck, modifier: Modifier = Modifier) {
    ServerCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
            Text("Parity check", style = AppTypography.Headline, color = TextPrimary)
        }
        Text(parity.displayStatus, style = AppTypography.Body, color = TextPrimary)
        val progress = parity.progress
        if (progress != null && (parity.running == true || parity.paused == true)) {
            ThinProgress(progress.coerceIn(0, 100) / 100f, Secondary, height = 4.dp)
            Text("${progress.coerceIn(0, 100)}% complete", style = AppTypography.Subheadline, color = TextSecondary)
        }
        parity.errors?.let { errors ->
            Text("Errors: $errors", style = AppTypography.Body, color = if (errors > 0) Error else TextSecondary)
        }
        parity.speed?.let { Text("Speed: $it MB/s", style = AppTypography.Body, color = TextPrimary) }
        parity.date?.let { Text("Last check: $it", style = AppTypography.Caption, color = TextMuted) }
    }
}

// MARK: - Action buttons

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ServerActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    color: Color = TextSecondary,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .serverFocus(readOnly = false)
            .clip(RoundedCornerShape(Radius.sm))
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(6.dp)
            .background(Surface, RoundedCornerShape(Radius.sm)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (enabled) color else TextDisabled, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun BusyIndicator() {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TextSecondary)
    }
}

// MARK: - Docker

fun containerIcon(kind: ContainerIconKind): ImageVector = when (kind) {
    ContainerIconKind.MOVIES -> Icons.Default.Movie
    ContainerIconKind.TV -> Icons.Default.Tv
    ContainerIconKind.DOWNLOADS -> Icons.Default.Download
    ContainerIconKind.PLAYER -> Icons.Default.PlayCircle
    ContainerIconKind.MUSIC -> Icons.Default.MusicNote
    ContainerIconKind.BOOKS -> Icons.AutoMirrored.Filled.MenuBook
    ContainerIconKind.SEARCH -> Icons.Default.Search
    ContainerIconKind.SUBTITLES -> Icons.Default.ClosedCaption
    ContainerIconKind.REQUESTS -> Icons.Default.PanTool
    ContainerIconKind.STATS -> Icons.Default.BarChart
    ContainerIconKind.NETWORK -> Icons.Default.Lan
    ContainerIconKind.DATABASE -> Icons.Default.TableChart
    ContainerIconKind.CACHE -> Icons.Default.Memory
    ContainerIconKind.GENERIC -> Icons.Default.Inventory2
}

private fun containerStateColor(state: UnraidContainerState): Color = when (state) {
    UnraidContainerState.RUNNING -> Success
    UnraidContainerState.PAUSED -> Warning
    UnraidContainerState.RESTARTING -> Info
    UnraidContainerState.STOPPED, UnraidContainerState.EXITED, UnraidContainerState.CREATED -> TextSecondary
    UnraidContainerState.DEAD, UnraidContainerState.UNKNOWN -> Error
}

@Composable
fun DockerContainerCard(
    container: UnraidDockerContainer,
    capabilities: UnraidCapabilities,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
    isRestarting: Boolean = false,
    isBusy: Boolean = false,
    onInspect: (() -> Unit)? = null,
    stateAvailable: Boolean = true
) {
    val displayedState = if (isRestarting) UnraidContainerState.RESTARTING else container.state
    val borderColor = when (displayedState) {
        UnraidContainerState.RUNNING -> Success
        UnraidContainerState.RESTARTING -> Warning
        UnraidContainerState.EXITED, UnraidContainerState.DEAD -> Error
        else -> DividerColor
    }
    val iconColor = when {
        container.isMediaStack -> Primary
        container.state.isRunning -> Secondary
        else -> TextMuted
    }
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CardBackground, shape)
            .border(1.dp, borderColor.copy(alpha = 0.3f), shape)
            .padding(horizontal = Spacing.sm, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Icon(containerIcon(container.iconKind), contentDescription = null, tint = iconColor, modifier = Modifier.width(32.dp).size(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                container.displayName,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                if (!stateAvailable) Pill("Last known: ${displayedState.displayName}", TextSecondary)
                else Pill(displayedState.displayName, containerStateColor(displayedState))
                container.formattedMemory?.let {
                    Text("•", style = Caption2, color = TextMuted)
                    Text(it, style = Caption2, color = TextSecondary)
                }
            }
        }
        if (onInspect != null) {
            IconButton(onClick = onInspect, modifier = Modifier.size(44.dp).serverFocus(readOnly = false)) {
                Icon(Icons.Outlined.Info, contentDescription = "Details for ${container.displayName}", tint = Secondary)
            }
        }
        if (isBusy || isRestarting) {
            BusyIndicator()
        } else {
            ServerActionButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Restart ${container.displayName}",
                onClick = onRestart,
                enabled = stateAvailable && container.state.isRunning && capabilities.dockerAction("restart").permitsAttempt
            )
            if (container.state.isRunning) {
                ServerActionButton(
                    icon = Icons.Default.Stop,
                    contentDescription = "Stop ${container.displayName}",
                    onClick = onStop,
                    enabled = stateAvailable && capabilities.dockerAction("stop").permitsAttempt,
                    color = Warning
                )
            } else {
                val paused = container.state == UnraidContainerState.PAUSED
                ServerActionButton(
                    icon = Icons.Default.PlayArrow,
                    contentDescription = "${if (paused) "Resume" else "Start"} ${container.displayName}",
                    onClick = onStart,
                    enabled = stateAvailable && container.state != UnraidContainerState.RESTARTING &&
                        container.state != UnraidContainerState.UNKNOWN && capabilities.dockerAction(if (paused) "unpause" else "start").permitsAttempt,
                    color = Success
                )
            }
        }
    }
}

/** "MEDIA STACK" / "OTHER CONTAINERS" group with an "n/m running" header. */
@Composable
fun ContainerGroupCard(
    title: String,
    containers: List<UnraidDockerContainer>,
    capabilities: UnraidCapabilities,
    busyContainerIds: Set<String>,
    restartingContainerIds: Set<String>,
    onInspect: (UnraidDockerContainer) -> Unit,
    onStart: (UnraidDockerContainer) -> Unit,
    onStop: (UnraidDockerContainer) -> Unit,
    onRestart: (UnraidDockerContainer) -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (showHeader) {
            Row(Modifier.padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = CaptionSemibold, color = TextSecondary, modifier = Modifier.weight(1f))
                Text("${containers.count { it.state.isRunning }}/${containers.size} running", style = Caption2, color = TextMuted)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            containers.forEach { container ->
                DockerContainerCard(
                    container = container,
                    capabilities = capabilities,
                    isBusy = container.id in busyContainerIds,
                    isRestarting = container.id in restartingContainerIds,
                    onInspect = { onInspect(container) },
                    onStart = { onStart(container) },
                    onStop = { onStop(container) },
                    onRestart = { onRestart(container) }
                )
            }
        }
    }
}

// MARK: - Virtual machines

fun vmIcon(kind: VmIconKind): ImageVector = when (kind) {
    VmIconKind.HOME -> Icons.Default.Home
    VmIconKind.DESKTOP -> Icons.Default.DesktopWindows
    VmIconKind.TERMINAL -> Icons.Default.Terminal
    VmIconKind.LAPTOP -> Icons.Default.LaptopMac
    VmIconKind.NETWORK -> Icons.Default.Router
    VmIconKind.SHIELD -> Icons.Default.Shield
    VmIconKind.CLOUD -> Icons.Default.Cloud
    VmIconKind.GAME -> Icons.Default.SportsEsports
    VmIconKind.GENERIC -> Icons.Default.ViewInAr
}

private fun vmStateColor(state: UnraidVmState): Color = when (state) {
    UnraidVmState.RUNNING -> Success
    UnraidVmState.PAUSED, UnraidVmState.SUSPENDED -> Warning
    UnraidVmState.STOPPED, UnraidVmState.SHUTTING_DOWN, UnraidVmState.IDLE -> TextSecondary
    UnraidVmState.CRASHED, UnraidVmState.UNKNOWN -> Error
}

@Composable
fun VMCard(
    vm: UnraidVm,
    capabilities: UnraidCapabilities,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onRequestForceStop: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    modifier: Modifier = Modifier,
    isRestarting: Boolean = false,
    isBusy: Boolean = false,
    stateAvailable: Boolean = true
) {
    var menuExpanded by remember(vm.id, vm.state, stateAvailable) { mutableStateOf(false) }
    val borderColor = when {
        isRestarting -> Warning
        vm.state == UnraidVmState.RUNNING -> Success
        vm.state == UnraidVmState.PAUSED -> Warning
        vm.state == UnraidVmState.CRASHED -> Error
        else -> DividerColor
    }
    val forceStopAllowed = stateAvailable && vm.state.canForceStop && capabilities.vmAction("forceStop").permitsAttempt
    val hasMenuAction = forceStopAllowed ||
        (vm.state == UnraidVmState.RUNNING && capabilities.vmAction("pause").permitsAttempt) ||
        (vm.state == UnraidVmState.PAUSED && capabilities.vmAction("resume").permitsAttempt)
    val shape = RoundedCornerShape(Radius.md)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(CardBackground, shape)
            .border(1.dp, borderColor.copy(alpha = 0.3f), shape)
            .padding(horizontal = Spacing.sm, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)
    ) {
        Icon(
            vmIcon(vm.iconKind),
            contentDescription = null,
            tint = if (vm.state.isRunning) Secondary else TextMuted,
            modifier = Modifier.width(32.dp).size(20.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                vm.name,
                style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isRestarting) {
                Pill("Restarting", Warning) {
                    CircularProgressIndicator(modifier = Modifier.size(8.dp), strokeWidth = 1.dp, color = Warning)
                }
            } else {
                if (!stateAvailable) Pill("Last known: ${vm.state.displayName}", TextSecondary)
                else Pill(vm.state.displayName, vmStateColor(vm.state))
            }
        }
        if (isBusy || isRestarting) {
            BusyIndicator()
        } else {
            ServerActionButton(
                icon = Icons.Default.Refresh,
                contentDescription = "Restart ${vm.name}",
                onClick = onRestart,
                enabled = stateAvailable && vm.state.isRunning && capabilities.vmAction("reboot").permitsAttempt
            )
            if (vm.state.isRunning) {
                ServerActionButton(
                    icon = Icons.Default.Stop,
                    contentDescription = "Stop ${vm.name}",
                    onClick = onStop,
                    enabled = stateAvailable && capabilities.vmAction("stop").permitsAttempt,
                    color = Warning,
                    onLongClick = if (forceStopAllowed) ({ menuExpanded = true }) else null
                )
            } else {
                val paused = vm.state == UnraidVmState.PAUSED
                ServerActionButton(
                    icon = Icons.Default.PlayArrow,
                    contentDescription = "${if (paused) "Resume" else "Start"} ${vm.name}",
                    onClick = onStart,
                    enabled = stateAvailable && vm.state != UnraidVmState.UNKNOWN && vm.state != UnraidVmState.SHUTTING_DOWN &&
                        capabilities.vmAction(if (paused) "resume" else "start").permitsAttempt,
                    color = Success
                )
            }
            if (hasMenuAction && stateAvailable) Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(44.dp).serverFocus(readOnly = false)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More actions for ${vm.name}", tint = TextSecondary)
                }
                AdaptiveDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    if (vm.state == UnraidVmState.RUNNING) {
                        DropdownMenuItem(
                            text = { Text("Pause") },
                            leadingIcon = { Icon(Icons.Default.Pause, contentDescription = null) },
                            enabled = stateAvailable && capabilities.vmAction("pause").permitsAttempt,
                            onClick = { menuExpanded = false; onPause() }
                        )
                    }
                    if (vm.state == UnraidVmState.PAUSED) {
                        DropdownMenuItem(
                            text = { Text("Resume") },
                            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                            enabled = stateAvailable && capabilities.vmAction("resume").permitsAttempt,
                            onClick = { menuExpanded = false; onResume() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Force Stop", color = if (forceStopAllowed) Error else TextDisabled) },
                        leadingIcon = { Icon(Icons.Default.PowerSettingsNew, contentDescription = null, tint = Error) },
                        enabled = forceStopAllowed,
                        onClick = { menuExpanded = false; onRequestForceStop() }
                    )
                }
            }
        }
    }
}

/** "Virtual Machines n/m running" with one [VMCard] per domain. */
@Composable
fun VMGroupCard(
    vms: List<UnraidVm>,
    capabilities: UnraidCapabilities,
    busyVmIds: Set<String>,
    restartingVmIds: Set<String>,
    onStart: (UnraidVm) -> Unit,
    onStop: (UnraidVm) -> Unit,
    onRestart: (UnraidVm) -> Unit,
    onRequestForceStop: (UnraidVm) -> Unit,
    onPause: (UnraidVm) -> Unit,
    onResume: (UnraidVm) -> Unit,
    modifier: Modifier = Modifier,
    stateAvailable: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(
            Modifier.padding(horizontal = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = Primary, modifier = Modifier.size(16.dp))
            Text("Virtual Machines", style = CaptionSemibold, color = TextSecondary, modifier = Modifier.weight(1f))
            Text(
                if (stateAvailable) "${vms.count { it.state.isRunning }}/${vms.size} running" else "Status unavailable",
                style = Caption2,
                color = TextMuted
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            vms.forEach { vm ->
                VMCard(
                    vm = vm,
                    capabilities = capabilities,
                    stateAvailable = stateAvailable,
                    isBusy = vm.id in busyVmIds,
                    isRestarting = vm.id in restartingVmIds,
                    onStart = { onStart(vm) },
                    onStop = { onStop(vm) },
                    onRestart = { onRestart(vm) },
                    onRequestForceStop = { onRequestForceStop(vm) },
                    onPause = { onPause(vm) },
                    onResume = { onResume(vm) }
                )
            }
        }
    }
}

// MARK: - Access summary

@Composable
fun UnraidAccessSummary(capabilities: UnraidCapabilities, modifier: Modifier = Modifier) {
    ServerCard(modifier = modifier, cornerRadius = Radius.md) {
        Text("API ${capabilities.apiVersion ?: "version unavailable"}", style = CaptionSemibold, color = TextPrimary)
        AccessRow("Docker controls", capabilities.dockerAction("start"))
        AccessRow("VM controls", capabilities.vmAction("start"))
        capabilities.issues.forEach { issue -> Text(issue, style = Caption2, color = TextMuted) }
        Text(
            "Refresh to recheck access after changing server permissions or updating the API.",
            style = Caption2,
            color = TextMuted
        )
    }
}

@Composable
private fun AccessRow(name: String, access: UnraidAccess) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$name: ${access.label}", style = AppTypography.Caption, color = TextPrimary)
        access.explanation?.let { Text(it, style = Caption2, color = TextSecondary) }
    }
}

// MARK: - Diagnostics content helpers

@Composable
fun MonospaceLogLine(timestamp: String, message: String, modifier: Modifier = Modifier) {
    Text(
        "$timestamp  ${message.take(4096)}",
        style = AppTypography.Caption.copy(fontFamily = FontFamily.Monospace),
        color = TextPrimary,
        modifier = modifier.fillMaxWidth()
    )
}
