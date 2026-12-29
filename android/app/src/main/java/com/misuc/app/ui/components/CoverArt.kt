package com.misuc.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors
import kotlin.math.abs

@Composable
fun CoverArt(
    seed: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    radius: Dp = 12.dp,
) {
    val hash = remember(seed) { abs(seed.hashCode()) }
    val palette = remember(hash) { palettes[hash % palettes.size] }
    val shape = if (radius >= size / 2) CircleShape else RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(palette)),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val accent = if (hash % 2 == 0) MisucColors.GoldSoft else MisucColors.TealSoft
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = w * 0.42f,
                center = Offset(w * 0.78f, h * 0.18f),
            )
            drawCircle(
                color = accent.copy(alpha = 0.55f),
                radius = w * (0.18f + (hash % 7) * 0.02f),
                center = Offset(w * 0.32f, h * 0.62f),
            )
            drawArc(
                color = Color.White.copy(alpha = 0.28f),
                startAngle = (hash % 180).toFloat(),
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.12f, h * 0.12f),
                size = Size(w * 0.76f, h * 0.76f),
                style = Stroke(width = w * 0.045f),
            )
            drawCircle(
                color = MisucColors.Ink.copy(alpha = 0.28f),
                radius = w * 0.16f,
                center = Offset(w * 0.68f, h * 0.70f),
            )
        }
    }
}

private val palettes = listOf(
    listOf(Color(0xFF0F766E), Color(0xFF2DD4BF), Color(0xFF134E4A)),
    listOf(Color(0xFF1F2937), Color(0xFFE4C37A), Color(0xFF3F2E12)),
    listOf(Color(0xFF0B3D3A), Color(0xFF7DE8DA), Color(0xFF042F2E)),
    listOf(Color(0xFF3F2E12), Color(0xFFF0D9A6), Color(0xFF1A1408)),
    listOf(Color(0xFF115E59), Color(0xFF2DD4BF), Color(0xFFE4C37A)),
    listOf(Color(0xFF111827), Color(0xFF0F766E), Color(0xFF7DE8DA)),
)
