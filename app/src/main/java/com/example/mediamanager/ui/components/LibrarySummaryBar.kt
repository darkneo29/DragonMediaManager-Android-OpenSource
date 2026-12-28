package com.example.mediamanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibrarySummaryBar(
    modifier: Modifier = Modifier,
    totalCount: Int,
    visibleCount: Int,
    missingCount: Int,
    label: String
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        SummaryPill(text = "$visibleCount shown", emphasis = true)
        SummaryPill(text = "$totalCount $label")
        if (missingCount > 0) {
            SummaryPill(text = "$missingCount missing subtitles", warning = true)
        }
    }
}

@Composable
private fun SummaryPill(
    text: String,
    emphasis: Boolean = false,
    warning: Boolean = false
) {
    Surface(
        color = when {
            warning -> Warning.copy(alpha = 0.18f)
            emphasis -> Primary.copy(alpha = 0.18f)
            else -> CardBackground
        },
        shape = RoundedCornerShape(Radius.pill)
    ) {
        Text(
            text = text,
            style = AppTypography.Caption,
            color = when {
                warning -> Warning
                emphasis -> Primary
                else -> TextSecondary
            },
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
        )
    }
}
