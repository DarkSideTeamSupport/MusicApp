package com.misuc.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.player.PlayerProgress
import com.misuc.app.player.PlayerUiState
import com.misuc.app.ui.theme.MisucColors
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

@Composable
private fun MiniProgressBar(progress: StateFlow<PlayerProgress>) {
    val value by progress.collectAsStateWithLifecycle()
    val fraction = if (value.durationMs > 0) {
        (value.positionMs.toFloat() / value.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val smoothProgress by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 500, easing = LinearEasing),
        label = "miniProgress",
    )
    LinearProgressIndicator(
        progress = { smoothProgress },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = MisucColors.Teal,
        trackColor = MisucColors.InkElevated,
    )
}

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    liked: Boolean,
    progress: StateFlow<PlayerProgress>,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onLike: () -> Unit,
    onArtist: () -> Unit,
) {
    val track = state.current
    AnimatedVisibility(
        visible = track != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
    ) {
        if (track == null) return@AnimatedVisibility
        val shape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(shape)
                .background(MisucColors.Card)
                .border(1.dp, MisucColors.Hairline, shape)
                .clickable(onClick = onOpen),
        ) {
            MiniProgressBar(progress)
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(seed = track.id, size = 46.dp, radius = 10.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = MisucColors.Text,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = track.artistName,
                        color = MisucColors.Gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable(onClick = onArtist).padding(top = 2.dp, bottom = 2.dp),
                    )
                }
                EqualizerBars(playing = state.isPlaying, modifier = Modifier.padding(end = 4.dp))
                IconButton(onClick = onLike) {
                    Icon(
                        imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Нравится",
                        tint = if (liked) MisucColors.Heart else MisucColors.Text,
                    )
                }
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Плей",
                        tint = MisucColors.Teal,
                    )
                }
            }
        }
    }
}
