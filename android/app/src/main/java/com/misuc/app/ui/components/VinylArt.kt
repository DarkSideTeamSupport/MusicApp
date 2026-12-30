package com.misuc.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VinylArt(
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
    spinning: Boolean = false,
) {
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF2A2A2E), Color(0xFF0A0A0C), Color(0xFF050505)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
        for (step in 1..18) {
            drawCircle(
                color = Color.White.copy(alpha = if (step % 3 == 0) 0.08f else 0.035f),
                radius = radius * (0.38f + step * 0.03f),
                center = center,
                style = Stroke(width = 1.2f),
            )
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(MisucColors.GoldSoft, MisucColors.Gold, Color(0xFFB8741E)),
                center = center,
                radius = radius * 0.28f,
            ),
            radius = radius * 0.28f,
            center = center,
        )
        drawCircle(color = Color(0xFF111111), radius = radius * 0.045f, center = center)
        val armStart = Offset(center.x + radius * 0.72f, center.y - radius * 0.78f)
        val armEnd = Offset(center.x + radius * 0.18f, center.y - radius * 0.08f)
        drawLine(
            color = Color(0xFFD8D8DC),
            start = armStart,
            end = armEnd,
            strokeWidth = radius * 0.035f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color(0xFFB0B0B6), radius = radius * 0.07f, center = armStart)
        if (spinning) {
            val tick = Offset(
                center.x + cos(0.8f) * radius * 0.62f,
                center.y + sin(0.8f) * radius * 0.62f,
            )
            drawCircle(color = MisucColors.Gold.copy(alpha = 0.55f), radius = 3.dp.toPx(), center = tick)
        }
    }
}
