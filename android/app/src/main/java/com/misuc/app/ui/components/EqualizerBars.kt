package com.misuc.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.misuc.app.ui.theme.MisucColors

@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(4) { index ->
            val pulse by transition.animateFloat(
                initialValue = 0.28f + index * 0.08f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(420 + index * 90, easing = LinearEasing),
                    RepeatMode.Reverse,
                ),
                label = "bar$index",
            )
            val fraction = if (playing) pulse else 0.28f
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18 * fraction).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (playing) MisucColors.Teal else MisucColors.Muted),
            )
        }
    }
}
