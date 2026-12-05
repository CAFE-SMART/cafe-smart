package com.cafesmart.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * Presentación indeterminada para una operación en curso.
 * El llamador controla si se muestra mediante el estado de su operación.
 */
@Composable
fun LoadingScreen(
    title: String = "Cargando Café Smart",
    message: String = "Preparando tu experiencia…",
    motion: Boolean = startupMotionEnabled(),
) {
    StartupArtwork(
        title = title,
        subtitle = message,
        motion = motion,
        indicator = { StartupProgress(motion) },
    )
}

@Composable
private fun StartupProgress(motion: Boolean) {
    val sweep = if (motion) rememberInfiniteTransition(label = "carga").animateFloat(
        initialValue = -0.32f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "pulso",
    ) else null
    Canvas(
        Modifier.widthIn(max = 260.dp).fillMaxWidth().height(7.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
    ) {
        val corners = CornerRadius(size.height / 2)
        drawRoundRect(Color(0xFF06305D), cornerRadius = corners)
        drawRoundRect(Color(0xFF0064A6), cornerRadius = corners, style = Stroke(1.dp.toPx()))
        val start = sweep?.value ?: .34f
        val left = start.coerceAtLeast(0f) * size.width
        val right = (start + .32f).coerceAtMost(1f) * size.width
        if (right > left) {
            drawRoundRect(
                Brush.horizontalGradient(listOf(Color(0xFF008CFF), Color(0xFF00E5FF)), left, right),
                topLeft = Offset(left, 0f),
                size = Size(right - left, size.height),
                cornerRadius = corners,
            )
        }
    }
}

@StartupPreviews
@Composable
private fun LoadingPreview() {
    LoadingScreen(motion = false)
}
