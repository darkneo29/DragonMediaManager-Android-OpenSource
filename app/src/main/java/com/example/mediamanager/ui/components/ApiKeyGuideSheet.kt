package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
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

/** Step-by-step API key instructions, copied from iOS `APIKeyGuideSheet.swift` (plus Bazarr). */
enum class ApiKeyGuideService(
    val title: String,
    val steps: List<String>,
    val notes: List<String>,
    val externalUrl: String? = null,
    val externalUrlLabel: String? = null
) {
    RADARR(
        title = "Radarr API Key",
        steps = listOf(
            "Open Radarr in your web browser",
            "Go to Settings (gear icon)",
            "Click on General",
            "Scroll down to the Security section",
            "Copy the API Key shown there"
        ),
        notes = listOf("Requires Radarr v3 or later")
    ),
    SONARR(
        title = "Sonarr API Key",
        steps = listOf(
            "Open Sonarr in your web browser",
            "Go to Settings (gear icon)",
            "Click on General",
            "Scroll down to the Security section",
            "Copy the API Key shown there"
        ),
        notes = listOf("Requires Sonarr v3 or later")
    ),
    BAZARR(
        title = "Bazarr API Key",
        steps = listOf(
            "Open Bazarr in your web browser",
            "Go to Settings (gear icon)",
            "Click on General",
            "Find the Security section",
            "Copy the API Key shown there"
        ),
        notes = listOf("Bazarr must already be connected to Radarr and Sonarr")
    ),
    SABNZBD(
        title = "SABnzbd API Key",
        steps = listOf(
            "Open SABnzbd in your web browser",
            "Click the Config icon (gear/wrench)",
            "Go to General → Security",
            "Copy the API Key shown there",
            "Tip: The API key is also visible in SABnzbd's URL bar"
        ),
        notes = listOf("Use the full API key, not the NZB key")
    ),
    TMDB(
        title = "TMDB Read Access Token",
        steps = listOf(
            "Go to themoviedb.org and sign in (or create a free account)",
            "Click your profile icon → Settings",
            "Click API in the left sidebar",
            "Request an API key if you haven't already",
            "Copy the Read Access Token (the longer one, starts with 'eyJ...')"
        ),
        notes = listOf(
            "Use the Read Access Token (v4 auth), not the API Key (v3)",
            "The token is much longer than the API key",
            "TMDB is free for personal use"
        ),
        externalUrl = "https://www.themoviedb.org/settings/api",
        externalUrlLabel = "Open TMDB API Settings"
    ),
    UNRAID(
        title = "Unraid API Key",
        steps = listOf(
            "Open your Unraid web interface",
            "Go to Settings → Management Access",
            "Click on API Keys",
            "Create a new key with 'viewer' role or higher",
            "Copy the generated API Key"
        ),
        notes = listOf(
            "Requires Unraid 7.2+ with built-in API",
            "For Unraid 6.x, install the Unraid Connect plugin first"
        )
    );

    val icon: ImageVector
        get() = when (this) {
            RADARR -> Icons.Default.Movie
            SONARR -> Icons.Default.LiveTv
            BAZARR -> Icons.Default.Description
            SABNZBD -> Icons.Default.Download
            TMDB -> Icons.Default.Star
            UNRAID -> Icons.Default.Storage
        }

    val accent: Color
        get() = when (this) {
            RADARR -> Warning
            SONARR -> Info
            BAZARR -> Secondary
            SABNZBD -> Success
            TMDB -> Color(0xFF17D1A3) // TMDB green
            UNRAID -> Primary
        }
}

/** Small "?" button placed beside an API key field. */
@Composable
fun ApiKeyHelpIconButton(service: ApiKeyGuideService, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
            contentDescription = "How to get your ${service.title}",
            tint = Secondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiKeyGuideSheet(service: ApiKeyGuideService, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uriHandler = LocalUriHandler.current

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Done", color = Secondary) }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Icon(service.icon, contentDescription = null, tint = service.accent, modifier = Modifier.size(48.dp))
                Text(service.title, style = AppTypography.Title2, color = TextPrimary)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.md))
                    .background(CardBackground)
                    .padding(Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                Text("Steps", style = AppTypography.Headline, color = TextPrimary)
                service.steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier.size(24.dp).clip(CircleShape).background(service.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${index + 1}", style = AppTypography.Caption, color = Background)
                        }
                        Spacer(Modifier.width(Spacing.sm))
                        Text(step, style = AppTypography.Body, color = TextSecondary)
                    }
                }
            }

            if (service.notes.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(Info.copy(alpha = 0.1f))
                        .padding(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Info, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(Spacing.xs))
                        Text("Notes", style = AppTypography.Headline, color = TextPrimary)
                    }
                    service.notes.forEach { note ->
                        Row {
                            Text("•", color = TextMuted)
                            Spacer(Modifier.width(Spacing.xs))
                            Text(note, style = AppTypography.Caption, color = TextSecondary)
                        }
                    }
                }
            }

            val url = service.externalUrl
            val label = service.externalUrlLabel
            if (url != null && label != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.md))
                        .background(service.accent)
                        .clickable { uriHandler.openUri(url) }
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(label, style = AppTypography.Headline, color = Color.White, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}
