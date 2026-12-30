package com.misuc.app.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HeartBroken
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.theme.MisucColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenu(
    track: Track?,
    liked: Boolean,
    downloaded: Boolean = false,
    downloading: Boolean = false,
    disliked: Boolean = false,
    albumTitle: String? = null,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onArtist: () -> Unit,
    onAlbum: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)? = null,
    onWave: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onDislike: (() -> Unit)? = null,
) {
    if (track == null) return
    val context = LocalContext.current
    var showDetails by remember(track.id) { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.Ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPlay)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(seed = track.id, size = 56.dp, radius = 12.dp)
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
                        "${track.artistName} · ${formatDuration(track.durationSec)}",
                        color = MisucColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (onWave != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 14.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF8B5E3C))
                        .clickable(onClick = onWave)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Моя волна по треку",
                        color = Color.White.copy(alpha = 0.86f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            track.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(MisucColors.Card),
            ) {
                MenuItem(
                    if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    if (liked) "Убрать из любимых" else "Нравится",
                    onLike,
                )
                if (onDownload != null) {
                    MenuItem(
                        Icons.Filled.Download,
                        when {
                            downloading -> "Скачивается…"
                            downloaded -> "Скачано"
                            else -> "Скачать"
                        },
                        onDownload,
                    )
                }
                if (onAddToPlaylist != null) {
                    MenuItem(Icons.AutoMirrored.Outlined.PlaylistAdd, "Добавить в плейлист", onAddToPlaylist)
                }
                MenuItem(Icons.Outlined.Share, "Поделиться") {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artistName}")
                    }
                    context.startActivity(Intent.createChooser(send, "Поделиться"))
                    onDismiss()
                }
                if (onPlayNext != null) {
                    MenuItem(Icons.Outlined.SkipNext, "Играть следующим", onPlayNext)
                }
                if (onAddToQueue != null) {
                    MenuItem(Icons.AutoMirrored.Outlined.QueueMusic, "Добавить в очередь", onAddToQueue)
                }
                MenuItem(Icons.Outlined.Person, "К артисту", onArtist)
                if (onAlbum != null) {
                    MenuItem(Icons.Outlined.Album, "К альбому", onAlbum)
                }
                MenuItem(Icons.Outlined.Info, "О треке") { showDetails = true }
            }
            if (onDislike != null) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(MisucColors.Card),
                ) {
                    MenuItem(
                        Icons.Outlined.HeartBroken,
                        if (disliked) "Убрать из дизлайков" else "Не нравится",
                        onDislike,
                    )
                }
            }
        }
    }
    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            containerColor = MisucColors.InkElevated,
            title = { Text("О треке", color = MisucColors.Text, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    DetailLine("Название", track.title)
                    DetailLine("Артист", track.artistName)
                    DetailLine("Альбом", albumTitle?.takeIf { it.isNotBlank() } ?: "Без альбома")
                    DetailLine("Длительность", formatDuration(track.durationSec))
                    DetailLine("Лайки", track.likesCount.toString())
                    DetailLine("Прослушивания", track.playsCount.toString())
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetails = false }) {
                    Text("Закрыть", color = MisucColors.Gold)
                }
            },
        )
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MisucColors.Text)
        Spacer(Modifier.width(16.dp))
        Text(text = label, color = MisucColors.Text, fontSize = 16.sp)
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Text(label, color = MisucColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    Text(
        value,
        color = MisucColors.Text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Start,
    )
}

private fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%d:%02d".format(safe / 60, safe % 60)
}
