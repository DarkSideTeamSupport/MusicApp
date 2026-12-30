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
                color = Color.White.copy(alpha = 0.18f),
                radius = w * 0.46f,
                center = Offset(w * 0.82f, h * 0.16f),
            )
            drawCircle(
                color = accent.copy(alpha = 0.42f),
                radius = w * (0.18f + (hash % 7) * 0.02f),
                center = Offset(w * 0.28f, h * 0.68f),
            )
            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = (hash % 180).toFloat(),
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.10f, h * 0.10f),
                size = Size(w * 0.80f, h * 0.80f),
                style = Stroke(width = w * 0.04f),
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.28f),
                radius = w * 0.18f,
                center = Offset(w * 0.70f, h * 0.74f),
            )
        }
    }
}

private val palettes = listOf(
    listOf(Color(0xFF1B3A4A), Color(0xFF3D7A8C), Color(0xFF0B1C24)),
    listOf(Color(0xFF3A2414), Color(0xFFC4843A), Color(0xFF1A1008)),
    listOf(Color(0xFF2A1840), Color(0xFF7A4AA8), Color(0xFF120A1C)),
    listOf(Color(0xFF163028), Color(0xFF3E8A72), Color(0xFF0A1814)),
    listOf(Color(0xFF3A1A22), Color(0xFFC45A6A), Color(0xFF18080C)),
    listOf(Color(0xFF1A2438), Color(0xFF4A6A9A), Color(0xFF0A1018)),
)
