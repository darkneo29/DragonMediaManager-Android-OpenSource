package com.example.mediamanager.ui.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.navigation.Screen
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Info
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

/** One row on the More screen. */
data class MoreDestination(
    val title: String,
    val subtitle: String,
    val route: String,
    val icon: ImageVector,
    val tint: Color
)

/** Sections shown on the More screen, in order. */
val moreDestinationSections: List<Pair<String, List<MoreDestination>>>
    get() = listOf(
        "Library" to listOf(
            MoreDestination("Downloads", "Queue, wanted and history", Screen.Downloads.route, Icons.Filled.Download, Secondary),
            MoreDestination("Calendar", "Upcoming movies and episodes", Screen.Calendar.route, Icons.Filled.CalendarMonth, Primary)
        ),
        "Server" to listOf(
            MoreDestination("Unraid", "Array, Docker containers and VMs", Screen.Server.route, Icons.Filled.Storage, Success),
            MoreDestination("Operations", "Alerts and background activity", Screen.Operations.route, Icons.Filled.NotificationsActive, Warning)
        ),
        "App" to listOf(
            MoreDestination("Settings", "Services, backups and preferences", Screen.Settings.route, Icons.Filled.Settings, TextSecondary),
            MoreDestination("What's New", "Feature log for recent releases", Screen.WhatsNew.route, Icons.Filled.AutoAwesome, Info)
        )
    )

/**
 * Compact-phone "More" tab: Downloads, Calendar, Unraid, Operations, Settings and What's New.
 *
 * @param onNavigate Called with the destination route (push onto the current stack)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onNavigate: (String) -> Unit
) {
    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(text = "More", style = AppTypography.Title1, color = TextPrimary) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        AdaptiveContent(
            modifier = Modifier.padding(padding),
            maxWidth = 720.dp
        ) { contentModifier ->
            LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                moreDestinationSections.forEach { (sectionTitle, destinations) ->
                    item(key = sectionTitle, contentType = "more_section") {
                        Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                            Text(
                                text = sectionTitle.uppercase(),
                                style = AppTypography.Caption.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = TextMuted,
                                modifier = Modifier.padding(start = Spacing.xs, bottom = Spacing.xs)
                            )
                            GradientBorderCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = Radius.md,
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                destinations.forEachIndexed { index, destination ->
                                    MoreRow(destination = destination, onClick = { onNavigate(destination.route) })
                                    if (index < destinations.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 64.dp),
                                            color = DividerColor,
                                            thickness = 1.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreRow(destination: MoreDestination, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(Radius.sm))
                .background(destination.tint.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = destination.tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.sm)
        ) {
            Text(text = destination.title, style = AppTypography.Headline, color = TextPrimary)
            Text(text = destination.subtitle, style = AppTypography.Caption, color = TextSecondary)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
    }
}
