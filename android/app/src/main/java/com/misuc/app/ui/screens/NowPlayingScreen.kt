package com.misuc.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.misuc.app.player.PlayerProgress
import com.misuc.app.player.PlayerUiState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.EqualizerBars
import com.misuc.app.ui.theme.MisucColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingScreen(
    player: PlayerUiState,
    progress: StateFlow<PlayerProgress>,
    liked: Boolean,
    albumTitle: String?,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onLike: () -> Unit,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onArtist: () -> Unit,
    onAlbum: (() -> Unit)?,
    onAddToPlaylist: () -> Unit = {},
) {
    val track = player.current ?: return
    val coverScale by animateFloatAsState(
        targetValue = if (player.isPlaying) 1f else 0.92f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "cover",
    )
    val playScale by animateFloatAsState(
        targetValue = if (player.isPlaying) 1f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "play",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Свернуть", tint = MisucColors.Text)
                }
                Text("Сейчас играет", color = MisucColors.Muted, modifier = Modifier.weight(1f))
                EqualizerBars(playing = player.isPlaying)
            }
            Spacer(Modifier.height(16.dp))
            CoverArt(seed = track.id, size = 292.dp, radius = 32.dp, modifier = Modifier.scale(coverScale))
            Spacer(Modifier.height(24.dp))
            Text(track.title, color = MisucColors.Text, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Text(
                text = track.artistName,
                color = MisucColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onArtist)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            if (!albumTitle.isNullOrBlank() && onAlbum != null) {
                Text(
                    albumTitle,
                    color = MisucColors.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onAlbum).padding(top = 6.dp),
                )
            }
            SeekBar(progress = progress, onSeek = onSeek)
            SeekBar(progress = progress, onSeek = onSeek)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onShuffle) {
                    Icon(Icons.Filled.Shuffle, "Перемешать", tint = if (player.shuffle) MisucColors.Teal else MisucColors.Muted)
                }
                IconButton(onClick = onPrev) {
                    Icon(Icons.Filled.SkipPrevious, "Назад", tint = MisucColors.Text, modifier = Modifier.size(36.dp))
                }
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .scale(playScale)
                        .clip(CircleShape)
                        .background(MisucColors.Gold)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        "Плей",
                        tint = MisucColors.Ink,
                        modifier = Modifier.size(40.dp),
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Filled.SkipNext, "Дальше", tint = MisucColors.Text, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onLike) {
                    Icon(
                        if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        "Нравится",
                        tint = if (liked) MisucColors.Heart else MisucColors.Text,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(onClick = onRepeat) {
                    Icon(
                        Icons.Filled.Repeat,
                        "Повтор",
                        tint = if (player.repeat) MisucColors.Teal else MisucColors.Muted,
                    )
                }
                IconButton(onClick = onAddToPlaylist) {
                    Icon(
                        Icons.Filled.PlaylistAdd,
                        "Добавить в плейлист",
                        tint = MisucColors.Teal,
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekBar(progress: StateFlow<PlayerProgress>, onSeek: (Long) -> Unit) {
    val value by progress.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Float?>(null) }
    val durationMs = value.durationMs.coerceAtLeast(1L)
    val currentFraction = (value.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val shownFraction = dragging ?: currentFraction
    val smoothFraction by animateFloatAsState(
        targetValue = shownFraction,
        animationSpec = tween(durationMillis = 500, easing = LinearEasing),
        label = "seek",
    )
    val shownPosition = if (dragging != null) {
        (shownFraction * durationMs).toLong()
    } else {
        value.positionMs
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = if (dragging != null) shownFraction else smoothFraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                val target = dragging
                dragging = null
                if (target != null) onSeek((target * durationMs).toLong())
            },
            colors = SliderDefaults.colors(thumbColor = MisucColors.Teal, activeTrackColor = MisucColors.Teal),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatMs(shownPosition), color = MisucColors.Muted, fontSize = 12.sp)
            Text(formatMs(value.durationMs), color = MisucColors.Muted, fontSize = 12.sp)
        }
    }
}

private fun formatMs(ms: Long): String {
    val total = (ms / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

