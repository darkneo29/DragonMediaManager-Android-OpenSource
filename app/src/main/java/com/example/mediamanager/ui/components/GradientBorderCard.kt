package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.mediamanager.ui.theme.AppGradients
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.cardPressEffect

/**
 * Draws the iOS-style purple → cyan gradient stroke around [shape].
 *
 * @param shape Outline shape (match the shape used to clip/background the element)
 * @param width Stroke width (default 1dp)
 * @param startAlpha Alpha of the purple (top-leading) end
 * @param endAlpha Alpha of the cyan (bottom-trailing) end
 */
fun Modifier.gradientBorder(
    shape: Shape = RoundedCornerShape(Radius.md),
    width: Dp = 1.dp,
    startAlpha: Float = 0.25f,
    endAlpha: Float = 0.1f
): Modifier = border(width = width, brush = AppGradients.cardBorder(startAlpha, endAlpha), shape = shape)

/** Gradient stroke with an arbitrary [brush]. */
fun Modifier.gradientBorder(
    brush: Brush,
    shape: Shape = RoundedCornerShape(Radius.md),
    width: Dp = 1.dp
): Modifier = border(width = width, brush = brush, shape = shape)

/**
 * Card surface (#242428) with a 1dp gradient border, matching the iOS card look.
 *
 * @param modifier Modifier applied to the card container
 * @param cornerRadius Corner radius, typically [Radius.md] (12) or [Radius.lg] (16)
 * @param contentPadding Inner padding around [content]
 * @param backgroundColor Card fill colour
 * @param borderStartAlpha Purple end alpha of the border gradient
 * @param borderEndAlpha Cyan end alpha of the border gradient
 * @param onClick Optional click handler; adds the shared card press effect
 * @param content Card content laid out in a [Column]
 */
@Composable
fun GradientBorderCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = Radius.lg,
    contentPadding: PaddingValues = PaddingValues(Spacing.md),
    backgroundColor: Color = CardBackground,
    borderStartAlpha: Float = 0.25f,
    borderEndAlpha: Float = 0.1f,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.cardPressEffect(onClick = onClick) else Modifier)
            .clip(shape)
            .background(backgroundColor, shape)
            .gradientBorder(shape = shape, startAlpha = borderStartAlpha, endAlpha = borderEndAlpha)
            .padding(contentPadding),
        content = content
    )
}
