package com.example.mediamanager.ui.screens.whatsnew

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowCircleUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.domain.model.WhatsNewCatalog
import com.example.mediamanager.domain.model.WhatsNewEntry
import com.example.mediamanager.domain.model.WhatsNewEntryKind
import com.example.mediamanager.domain.model.WhatsNewRelease
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary

/** Accent colour for an entry kind: New = cyan, Improved = purple, Fixed = green. */
val WhatsNewEntryKind.accentColor: Color
    get() = when (this) {
        WhatsNewEntryKind.NewFeature -> Secondary
        WhatsNewEntryKind.Improvement -> Primary
        WhatsNewEntryKind.Fix -> Success
    }

private val WhatsNewEntryKind.icon: ImageVector
    get() = when (this) {
        WhatsNewEntryKind.NewFeature -> Icons.Filled.AutoAwesome
        WhatsNewEntryKind.Improvement -> Icons.Filled.ArrowCircleUp
        WhatsNewEntryKind.Fix -> Icons.Filled.Build
    }

/**
 * "What's New" Feature Log: releases grouped into gradient-bordered cards (iOS `WhatsNewView`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewScreen(
    onBackClick: () -> Unit,
    releases: List<WhatsNewRelease> = WhatsNewCatalog.releases
) {
    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(text = "What's New", style = AppTypography.Headline, color = TextPrimary)
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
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
                contentPadding = PaddingValues(
                    start = Spacing.md,
                    end = Spacing.md,
                    top = Spacing.sm,
                    bottom = Spacing.xl
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item(key = "hero", contentType = "whats_new_hero") {
                    FeatureLogHero(modifier = Modifier.widthIn(max = 720.dp))
                }
                items(releases, key = { it.id }, contentType = { "whats_new_release" }) { release ->
                    ReleaseSection(release = release, modifier = Modifier.widthIn(max = 720.dp))
                }
            }
        }
    }
}

@Composable
private fun FeatureLogHero(modifier: Modifier = Modifier) {
    GradientBorderCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = Radius.md
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.AutoAwesomeMotion,
                contentDescription = null,
                tint = Secondary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "Feature Log",
                style = AppTypography.Title2,
                color = TextPrimary,
                modifier = Modifier.padding(start = Spacing.xs)
            )
        }
        Text(
            text = "This screen tracks the features and improvements added to Dragon Media Manager.",
            style = AppTypography.Body,
            color = TextSecondary,
            modifier = Modifier.padding(top = Spacing.sm)
        )
    }
}

@Composable
private fun ReleaseSection(release: WhatsNewRelease, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = release.title.uppercase(),
            style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp),
            color = TextMuted,
            modifier = Modifier.padding(start = Spacing.xs, bottom = Spacing.xs)
        )
        GradientBorderCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = Radius.md,
            contentPadding = PaddingValues(0.dp)
        ) {
            release.entries.forEachIndexed { index, entry ->
                WhatsNewRow(entry)
                if (index < release.entries.lastIndex) {
                    HorizontalDivider(color = DividerColor, thickness = 1.dp)
                }
            }
        }
        Text(
            text = release.subtitle,
            style = AppTypography.Caption,
            color = TextMuted,
            modifier = Modifier.padding(start = Spacing.xs, top = Spacing.xs)
        )
    }
}

@Composable
private fun WhatsNewRow(entry: WhatsNewEntry) {
    val accent = entry.kind.accentColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = entry.kind.icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
        ) {
            Text(
                text = entry.kind.label.uppercase(),
                style = AppTypography.Caption.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                ),
                color = accent
            )
            Text(
                text = entry.title,
                style = AppTypography.Body.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary
            )
            Text(
                text = entry.description,
                style = AppTypography.Caption,
                color = TextSecondary
            )
        }
    }
}
