package com.example.mediamanager.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.Warning

/** Chip title (iOS `ReleaseRadarEventFilter.title`). */
val ReleaseRadarFilter.chipTitle: String
    get() = when (this) {
        ReleaseRadarFilter.THEATERS -> "In Theaters"
        ReleaseRadarFilter.DIGITAL -> "Digital"
        ReleaseRadarFilter.PHYSICAL -> "Physical"
        ReleaseRadarFilter.TV_EPISODES -> "TV Episodes"
    }

/** Tint: In Theaters purple, Digital cyan, Physical amber, TV Episodes green. */
val ReleaseRadarFilter.tint: Color
    get() = when (this) {
        ReleaseRadarFilter.THEATERS -> Primary
        ReleaseRadarFilter.DIGITAL -> Secondary
        ReleaseRadarFilter.PHYSICAL -> Warning
        ReleaseRadarFilter.TV_EPISODES -> Success
    }

val ReleaseRadarFilter.icon: ImageVector
    get() = when (this) {
        ReleaseRadarFilter.THEATERS -> Icons.Filled.ConfirmationNumber
        ReleaseRadarFilter.DIGITAL -> Icons.Filled.SmartDisplay
        ReleaseRadarFilter.PHYSICAL -> Icons.Filled.Inventory2
        ReleaseRadarFilter.TV_EPISODES -> Icons.Filled.Tv
    }

/**
 * Release Radar filter chips shared by Home and Calendar (iOS `ReleaseRadarFilterBar`). Enabled chips
 * use a tinted fill (16%) and stroke (45%) instead of a solid fill so they don't compete with posters.
 */
@Composable
fun ReleaseRadarFilterBar(
    enabledFilters: Set<ReleaseRadarFilter>,
    onToggle: (ReleaseRadarFilter) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = Spacing.md)
) {
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        ReleaseRadarFilter.entries.forEach { filter ->
            val enabled = filter in enabledFilters
            val shape = RoundedCornerShape(50)
            val tint = filter.tint
            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(if (enabled) tint.copy(alpha = 0.16f) else CardBackground, shape)
                    .border(
                        BorderStroke(1.dp, if (enabled) tint.copy(alpha = 0.45f) else DividerColor),
                        shape
                    )
                    .clickable(role = Role.Checkbox) { onToggle(filter) }
                    .semantics { stateDescription = if (enabled) "Enabled" else "Disabled" }
                    .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                val color = if (enabled) tint else TextMuted
                Icon(filter.icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
                Text(
                    text = filter.chipTitle,
                    style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                    color = color
                )
            }
        }
    }
}
