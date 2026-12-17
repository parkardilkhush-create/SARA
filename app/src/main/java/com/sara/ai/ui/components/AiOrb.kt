package com.sara.ai.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.sara.ai.ui.OrbState

@Composable
fun AiOrb(state: OrbState, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")

    val pulseDuration = when (state) {
        OrbState.LISTENING -> 500
        OrbState.THINKING -> 800
        OrbState.SPEAKING -> 350
        else -> 1800
    }

    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(pulseDuration), RepeatMode.Reverse),
        label = "pulse"
    )

    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(if (state == OrbState.THINKING) 1200 else 6000, easing = LinearEasing)
        ),
        label = "spin"
    )

    val color by animateColorAsState(
        targetValue = orbColor(state),
        animationSpec = tween(500),
        label = "orbColor"
    )

    Canvas(
        modifier = modifier
            .size(220.dp)
            .graphicsLayer { scaleX = pulse; scaleY = pulse }
    ) {
        val radius = size.minDimension / 2f
        val c = center

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.85f), color.copy(alpha = 0.05f)),
                center = c,
                radius = radius
            ),
            radius = radius,
            center = c
        )
        drawCircle(
            color = color,
            radius = radius * 0.6f,
            center = c,
            style = Stroke(width = 2.dp.toPx())
        )
        rotate(degrees = spin, pivot = c) {
            drawArc(
                color = color,
                startAngle = 0f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(c.x - radius * 0.85f, c.y - radius * 0.85f),
                size = Size(radius * 1.7f, radius * 1.7f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        drawCircle(color = color, radius = radius * 0.12f, center = c)
    }
}

private fun orbColor(state: OrbState): Color = when (state) {
    OrbState.IDLE -> Color(0xFF00E5FF)
    OrbState.LISTENING -> Color(0xFF00FF9C)
    OrbState.THINKING -> Color(0xFFB388FF)
    OrbState.SPEAKING -> Color(0xFF40C4FF)
    OrbState.EXECUTING -> Color(0xFFFFB74D)
    OrbState.ERROR -> Color(0xFFFF5252)
}
