package com.misuc.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors

@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val pulses = List(BARS) { index ->
        transition.animateFloat(
            initialValue = 0.28f + index * 0.08f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(420 + index * 90, easing = LinearEasing),
                RepeatMode.Reverse,
            ),
            label = "bar$index",
        )
    }
    val color = if (playing) MisucColors.Teal else MisucColors.Muted
    Canvas(
        modifier = modifier
            .height(18.dp)
            .width((BARS * 6 - 3).dp),
    ) {
        val barWidth = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val canvasHeight = size.height
        for (index in 0 until BARS) {
            val fraction = if (playing) pulses[index].value else 0.28f
            val barHeight = canvasHeight * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(index * (barWidth + gap), canvasHeight - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

private const val BARS = 4
