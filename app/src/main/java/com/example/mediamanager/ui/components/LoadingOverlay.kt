package com.example.mediamanager.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.mediamanager.ui.theme.LoadingBoxBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing

/**
 * Rotating 70% arc with a purple → cyan sweep gradient over a faint white track (iOS spinner).
 *
 * @param size Spinner diameter (iOS uses 60dp in the overlay)
 * @param strokeWidth Arc thickness
 */
@Composable
fun GradientSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 60.dp,
    strokeWidth: Dp = 4.dp
) {
    val transition = rememberInfiniteTransition(label = "gradientSpinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gradientSpinnerRotation"
    )

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "Loading" }
            .rotate(rotation)
    ) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(
            color = Color.White.copy(alpha = 0.1f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke)
        )
        drawArc(
            brush = Brush.sweepGradient(
                0f to Primary,
                0.7f to Secondary,
                1f to Primary,
                center = center
            ),
            startAngle = 0f,
            sweepAngle = 252f, // 70% of a full turn
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * A full-screen loading overlay matching iOS: black@0.7 scrim, #1A1A2E rounded box (radius 16)
 * with a gradient-bordered [GradientSpinner] and optional message. Consumes taps.
 *
 * @param modifier Modifier for the overlay
 * @param showBackground Whether to show the black@0.7 scrim
 * @param message Optional caption under the spinner
 */
@Composable
fun LoadingOverlay(
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
    message: String? = null
) {
    val boxShape = RoundedCornerShape(Radius.lg)
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .then(
                if (showBackground) {
                    Modifier.background(Color.Black.copy(alpha = 0.7f))
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .shadow(
                        elevation = 20.dp,
                        shape = boxShape,
                        ambientColor = Primary.copy(alpha = 0.3f),
                        spotColor = Primary.copy(alpha = 0.3f)
                    )
                    .background(LoadingBoxBackground, boxShape)
                    .gradientBorder(
                        brush = Brush.linearGradient(
                            listOf(Primary.copy(alpha = 0.3f), Secondary.copy(alpha = 0.3f))
                        ),
                        shape = boxShape
                    )
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                GradientSpinner()
            }

            if (message != null) {
                Text(
                    text = message,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Spacing.xl)
                )
            }
        }
    }
}

/**
 * A centered loading indicator without overlay.
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        GradientSpinner(size = 44.dp)
    }
}
