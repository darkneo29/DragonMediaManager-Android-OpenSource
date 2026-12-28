package com.example.mediamanager.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary

/**
 * A pill-shaped badge displaying metadata like year, runtime, or quality.
 * Uses the primary (violet) color with subtle transparency.
 *
 * @param text The text to display in the pill
 * @param modifier Modifier for the pill
 */
@Composable
fun MetaPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .border(
                width = 1.dp,
                color = Primary.copy(alpha = 0.3f),
                shape = RoundedCornerShape(Radius.pill)
            ),
        shape = RoundedCornerShape(Radius.pill),
        color = Primary.copy(alpha = 0.15f)
    ) {
        Text(
            text = text,
            style = AppTypography.Caption,
            color = TextPrimary,
            modifier = Modifier.padding(
                horizontal = Spacing.xs,
                vertical = Spacing.xxs
            )
        )
    }
}

/**
 * A row of MetaPills, commonly used for displaying multiple metadata items.
 *
 * @param items List of strings to display as pills
 * @param modifier Modifier for the row
 */
@Composable
fun MetaPillRow(
    items: List<String>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            MetaPill(text = item)
        }
    }
}
