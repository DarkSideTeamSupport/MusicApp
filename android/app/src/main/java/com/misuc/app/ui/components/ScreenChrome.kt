package com.misuc.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors

@Composable
fun ScreenBackground(
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        if (glow) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = Path().apply {
                    moveTo(size.width * 0.42f, 0f)
                    cubicTo(
                        size.width * 0.95f,
                        size.height * 0.08f,
                        size.width * 0.55f,
                        size.height * 0.28f,
                        size.width,
                        size.height * 0.34f,
                    )
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF1A3A48), Color(0xFF0A1820), Color.Transparent),
                    ),
                )
                drawPath(
                    path = path,
                    color = MisucColors.Teal.copy(alpha = 0.35f),
                    style = Stroke(width = 2.dp.toPx()),
                )
                val bottom = Path().apply {
                    moveTo(0f, size.height)
                    cubicTo(
                        size.width * 0.2f,
                        size.height * 0.78f,
                        size.width * 0.55f,
                        size.height * 0.92f,
                        size.width,
                        size.height * 0.72f,
                    )
                    lineTo(size.width, size.height)
                    close()
                }
                drawPath(
                    path = bottom,
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF3A1810), Color(0xFF102028), Color.Transparent),
                        start = Offset(0f, size.height),
                        end = Offset(size.width, size.height * 0.7f),
                    ),
                )
            }
        }
        content()
    }
}

