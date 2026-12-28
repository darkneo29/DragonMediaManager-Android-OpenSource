package com.example.mediamanager.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.ui.theme.PosterCapsuleBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.Warning
import kotlin.math.roundToInt

/**
 * Library state shown as a labelled capsule on posters (iOS `MovieLibraryStatus` /
 * `TVShowLibraryStatus`). Use [forMovie] / [forSeries] to derive from library data.
 */
sealed interface PosterStatus {
    /** Short capsule label, or null for icon-only statuses. */
    val label: String?

    /** Optional leading capsule icon. */
    val icon: ImageVector?

    /** Text/icon/stroke colour. */
    val color: Color

    /** Spoken description for accessibility. */
    val accessibilityDescription: String

    /** Download progress 0..100 when downloading, otherwise null. */
    val progressPercent: Float? get() = null

    /** Whether the poster should be dimmed (55% alpha). */
    val isDimmed: Boolean get() = false

    /**
     * Active download.
     * @param percent Progress 0..100
     * @param episodeCount Number of queued episodes (TV); >1 shows "N eps" instead of a percentage
     */
    data class Downloading(val percent: Float, val episodeCount: Int = 1) : PosterStatus {
        private val roundedPercent: Int get() = percent.coerceIn(0f, 100f).roundToInt()
        override val label: String
            get() = if (episodeCount > 1) "$episodeCount eps" else "$roundedPercent%"
        override val icon: ImageVector get() = Icons.Filled.ArrowDownward
        override val color: Color get() = Secondary
        override val accessibilityDescription: String
            get() = if (episodeCount > 1) "Downloading $episodeCount episodes" else "Downloading, $roundedPercent percent"
        override val progressPercent: Float get() = percent.coerceIn(0f, 100f)
    }

    /** Monitored, released, no file. */
    data object Missing : PosterStatus {
        override val label: String get() = "Missing"
        override val icon: ImageVector? get() = null
        override val color: Color get() = Warning
        override val accessibilityDescription: String get() = "Missing"
    }

    /** Not yet released / no episodes yet. */
    data object Upcoming : PosterStatus {
        override val label: String get() = "Upcoming"
        override val icon: ImageVector? get() = null
        override val color: Color get() = Primary
        override val accessibilityDescription: String get() = "Upcoming"
    }

    /** Not monitored; poster renders dimmed with an eye-slash capsule. */
    data object Unmonitored : PosterStatus {
        override val label: String? get() = null
        override val icon: ImageVector get() = Icons.Filled.VisibilityOff
        override val color: Color get() = TextMuted
        override val accessibilityDescription: String get() = "Not monitored"
        override val isDimmed: Boolean get() = true
    }

    /** File on disk; [qualityLabel] like "1080p" / "4K" (null hides the capsule). */
    data class Downloaded(val qualityLabel: String? = null) : PosterStatus {
        override val label: String? get() = qualityLabel?.takeIf { it.isNotBlank() }
        override val icon: ImageVector? get() = null
        override val color: Color get() = TextPrimary
        override val accessibilityDescription: String
            get() = label?.let { "Downloaded, $it" } ?: "Downloaded"
    }

    /** TV: some episodes downloaded. */
    data class Partial(val have: Int, val total: Int) : PosterStatus {
        override val label: String get() = "$have/$total"
        override val icon: ImageVector? get() = null
        override val color: Color get() = Warning
        override val accessibilityDescription: String get() = "$have of $total episodes downloaded"
    }

    /** TV: every episode downloaded. */
    data object Complete : PosterStatus {
        override val label: String get() = "Complete"
        override val icon: ImageVector? get() = null
        override val color: Color get() = Success
        override val accessibilityDescription: String get() = "All episodes downloaded"
    }

    companion object {
        /** Mirrors iOS `MovieLibraryStatus(movie:downloadProgress:)` precedence. */
        fun forMovie(
            hasFile: Boolean?,
            monitored: Boolean,
            isUpcoming: Boolean,
            downloadPercent: Float? = null,
            qualityLabel: String? = null
        ): PosterStatus = when {
            downloadPercent != null -> Downloading(downloadPercent)
            hasFile == true -> Downloaded(qualityLabel)
            !monitored -> Unmonitored
            isUpcoming -> Upcoming
            hasFile == false -> Missing
            else -> Downloaded(null)
        }

        /** Mirrors iOS `TVShowLibraryStatus(show:activity:)` precedence. */
        fun forSeries(
            monitored: Boolean,
            episodeFileCount: Int,
            episodeCount: Int,
            downloadPercent: Float? = null,
            downloadingEpisodes: Int = 1
        ): PosterStatus = when {
            downloadPercent != null -> Downloading(downloadPercent, downloadingEpisodes)
            !monitored -> Unmonitored
            episodeCount == 0 -> Upcoming
            episodeFileCount >= episodeCount -> Complete
            else -> Partial(episodeFileCount, episodeCount)
        }
    }
}

/**
 * Small black@0.72 capsule with a coloured 1dp stroke (status colour @0.5), icon and label.
 * Renders nothing when the status has neither label nor icon (e.g. `Downloaded(null)`).
 */
@Composable
fun PosterStatusCapsule(
    status: PosterStatus,
    modifier: Modifier = Modifier
) {
    val label = status.label
    val icon = status.icon
    if (label == null && icon == null) return

    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clearAndSetSemantics { }
            .background(PosterCapsuleBackground, shape)
            .border(1.dp, status.color.copy(alpha = 0.5f), shape)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = status.color,
                modifier = Modifier.size(10.dp)
            )
        }
        if (label != null) {
            Text(
                text = label,
                color = status.color,
                style = TextStyle(
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
    }
}
