package com.misuc.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
            .background(
                Brush.verticalGradient(
                    listOf(MisucColors.InkElevated, MisucColors.Ink, MisucColors.Ink),
                ),
            ),
    ) {
        if (glow) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 40.dp, y = (-30).dp)
                    .size(220.dp)
                    .clip(CircleShape)
                    .background(MisucColors.Teal.copy(alpha = 0.16f)),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-50).dp, y = 40.dp)
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(MisucColors.Gold.copy(alpha = 0.10f)),
            )
        }
        content()
    }
}
