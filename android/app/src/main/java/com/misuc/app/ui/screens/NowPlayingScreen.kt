package com.misuc.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HeartBroken
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.misuc.app.data.model.Track
import com.misuc.app.player.PlayerProgress
import com.misuc.app.player.PlayerUiState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.SleepTimerSheet
import com.misuc.app.ui.theme.MisucColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

data class SleepTimerUi(
    val active: Boolean = false,
    val remainingMs: Long = 0L,
    val endOfTrack: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    player: PlayerUiState,
    progress: StateFlow<PlayerProgress>,
    liked: Boolean,
    albumTitle: String?,
    headerTitle: String,
    downloaded: Boolean,
    downloading: Boolean,
    sleepTimer: SleepTimerUi,
    onClose: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onRepeat: () -> Unit,
    onArtist: () -> Unit,
    onAlbum: (() -> Unit)?,
    onMore: () -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onDownload: () -> Unit,
    onSleepEndOfTrack: (Boolean) -> Unit,
    onStartSleep: (Int) -> Unit,
    onStopSleep: () -> Unit,
) {
    val track = player.current ?: return
    val context = LocalContext.current
    var showLyrics by remember { mutableStateOf(false) }
    var lyricsExpanded by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink)
            .systemBarsPadding(),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Свернуть", tint = MisucColors.Text)
            }
            Text(
                headerTitle,
                color = MisucColors.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showQueue = true }) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Очередь", tint = MisucColors.Text)
            }
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Ещё", tint = MisucColors.Text)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (showLyrics) {
                LyricsCard(
                    track = track,
                    expanded = lyricsExpanded,
                    onToggleExpand = { lyricsExpanded = !lyricsExpanded },
                )
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val side = min(maxWidth, maxHeight)
                    CoverArt(seed = track.id, size = side, radius = 28.dp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(seed = track.id, size = 52.dp, radius = 26.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artistName,
                    color = MisucColors.Muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clickable(onClick = onArtist)
                        .padding(top = 2.dp),
                )
            }
            IconButton(
                onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artistName}")
                    }
                    context.startActivity(Intent.createChooser(send, "Поделиться"))
                },
            ) {
                Icon(Icons.Outlined.Share, contentDescription = "Поделиться", tint = MisucColors.Text)
            }
            IconButton(onClick = onMore) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Меню трека", tint = MisucColors.Text)
            }
        }

        SeekBar(progress = progress, onSeek = onSeek)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(84.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDislike) {
                Icon(Icons.Outlined.HeartBroken, contentDescription = "Не нравится", tint = MisucColors.Muted)
            }
            IconButton(onClick = onPrev) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Назад", tint = MisucColors.Text, modifier = Modifier.size(36.dp))
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MisucColors.Gold)
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (player.isPlaying) "Пауза" else "Играть",
                    tint = MisucColors.Ink,
                    modifier = Modifier.size(36.dp),
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Дальше", tint = MisucColors.Text, modifier = Modifier.size(36.dp))
            }
            IconButton(onClick = onLike) {
                Icon(
                    if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Нравится",
                    tint = if (liked) MisucColors.Heart else MisucColors.Text,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundAction(
                selected = player.repeat,
                onClick = onRepeat,
                contentDescription = "Повтор",
            ) {
                Icon(Icons.Outlined.Repeat, contentDescription = null, tint = if (player.repeat) MisucColors.Gold else MisucColors.Text)
            }
            RoundAction(
                selected = showLyrics,
                onClick = { showLyrics = !showLyrics },
                contentDescription = "Текст песни",
            ) {
                Icon(Icons.Outlined.Lyrics, contentDescription = null, tint = MisucColors.Text)
            }
            RoundAction(
                selected = sleepTimer.active,
                onClick = { showSleep = true },
                contentDescription = "Таймер сна",
            ) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = if (sleepTimer.active) MisucColors.Gold else MisucColors.Text)
            }
            RoundAction(
                selected = downloaded || downloading,
                onClick = onDownload,
                contentDescription = "Скачать",
            ) {
                when {
                    downloading -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MisucColors.Gold,
                        strokeWidth = 2.dp,
                    )
                    downloaded -> Icon(Icons.Filled.Check, contentDescription = null, tint = MisucColors.Gold)
                    else -> Icon(Icons.Filled.Download, contentDescription = null, tint = MisucColors.Text)
                }
            }
        }
    }
    }

    if (showQueue) {
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            containerColor = MisucColors.InkElevated,
        ) {
            Text(
                "Очередь",
                color = MisucColors.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.padding(bottom = 24.dp)) {
                itemsIndexed(player.queue, key = { _, item -> item.id }) { index, item ->
                    QueueRow(
                        track = item,
                        current = index == player.index,
                        onClick = {
                            onPlayQueueIndex(index)
                            showQueue = false
                        },
                    )
                }
            }
        }
    }

    if (showSleep) {
        SleepTimerSheet(
            active = sleepTimer.active,
            remainingMs = sleepTimer.remainingMs,
            endOfTrack = sleepTimer.endOfTrack,
            onEndOfTrack = onSleepEndOfTrack,
            onStart = onStartSleep,
            onStop = onStopSleep,
            onDismiss = { showSleep = false },
        )
    }
}

@Composable
private fun LyricsCard(
    track: Track,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(28.dp))
            .background(MisucColors.Card)
            .clickable(onClick = onToggleExpand)
            .padding(22.dp),
    ) {
        Text(
            if (expanded) "Свернуть" else "Развернуть",
            color = MisucColors.Muted,
            modifier = Modifier.align(Alignment.TopEnd),
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                track.title,
                color = MisucColors.Text,
                fontWeight = FontWeight.Black,
                fontSize = if (expanded) 36.sp else 32.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                track.artistName,
                color = MisucColors.Muted,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp),
            )
            Text(
                "Синхронизированный текст для этого трека пока не загружен",
                color = MisucColors.Muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
    }
}

@Composable
private fun RoundAction(
    selected: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MisucColors.Card)
            .then(
                if (selected) Modifier.border(1.5.dp, MisucColors.Text, RoundedCornerShape(22.dp))
                else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier, contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun QueueRow(track: Track, current: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(seed = track.id, size = 44.dp, radius = 10.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                track.title,
                color = if (current) MisucColors.Gold else MisucColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(track.artistName, color = MisucColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SeekBar(progress: StateFlow<PlayerProgress>, onSeek: (Long) -> Unit) {
    val value by progress.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf<Float?>(null) }
    var widthPx by remember { mutableStateOf(1) }
    val durationMs = value.durationMs.coerceAtLeast(1L)
    val durationState = rememberUpdatedState(durationMs)
    val seekState = rememberUpdatedState(onSeek)
    val currentFraction = (value.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val shownFraction = dragging ?: currentFraction
    val shownPosition = if (dragging != null) {
        (shownFraction * durationMs).toLong()
    } else {
        value.positionMs
    }
    val density = LocalDensity.current
    val thumbPx = with(density) { 14.dp.toPx() }
    fun fractionAt(x: Float): Float = (x / widthPx.toFloat()).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val fraction = fractionAt(offset.x)
                        dragging = null
                        seekState.value((fraction * durationState.value).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> dragging = fractionAt(offset.x) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragging = fractionAt(change.position.x)
                        },
                        onDragEnd = {
                            val target = dragging
                            dragging = null
                            if (target != null) {
                                seekState.value((target * durationState.value).toLong())
                            }
                        },
                        onDragCancel = { dragging = null },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MisucColors.Card),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(shownFraction)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MisucColors.Text),
            )
            Box(
                modifier = Modifier
                    .offset {
                        val x = ((widthPx - thumbPx) * shownFraction).roundToInt()
                        IntOffset(x, 0)
                    }
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MisucColors.Text),
            )
        }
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
