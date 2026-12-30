package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.MisucField
import com.misuc.app.ui.components.MisucPrimaryButton
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun CollectionScreen(
    state: CatalogState,
    onLikes: () -> Unit,
    onPlayWave: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onSearch: () -> Unit,
    onAuth: () -> Unit,
    onUpload: () -> Unit,
    onImportUrl: (String) -> Unit = {},
    onImportStart: () -> Unit = {},
    onImportDismiss: () -> Unit = {},
) {
    val tracks = state.feed?.tracks.orEmpty()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Коллекция",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                )
                IconButton(onClick = onUpload) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = "Загрузить", tint = MisucColors.Teal)
                }
                IconButton(onClick = onAuth) {
                    Icon(Icons.Filled.Person, contentDescription = "Профиль", tint = MisucColors.Text)
                }
                IconButton(onClick = onSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(MisucColors.TealDeep, MisucColors.Teal, MisucColors.Gold)))
                    .clickable(onClick = onPlayWave)
                    .padding(20.dp),
            ) {
                Text("Моя волна по коллекции", color = MisucColors.Ink, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MisucColors.Ink)
                    Text("Коллекция", color = MisucColors.Ink, fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
            }
            Text(
                "У вашей музыки есть цвет",
                color = MisucColors.Muted,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onLikes)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(MisucColors.Heart, MisucColors.Gold))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MisucColors.Text, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Мне нравится", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("${state.likedTracks.size} треков", color = MisucColors.Muted)
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MisucColors.Card)
                    .padding(16.dp),
            ) {
                Text("Перенести плейлист", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Вставьте ссылку на плейлист Spotify или Яндекс.Музыки — треки скачаются по очереди",
                    color = MisucColors.Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                val progress = state.importProgress
                if (progress != null && progress.running) {
                    val fraction = if (progress.total > 0) progress.done.toFloat() / progress.total else 0f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MisucColors.Teal,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Скачиваем ${progress.done} из ${progress.total}" +
                                if (progress.sourceLabel.isNotBlank()) " · ${progress.sourceLabel}" else "",
                            color = MisucColors.Text,
                            fontSize = 13.sp,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { fraction.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(4.dp),
                        color = MisucColors.Teal,
                        trackColor = MisucColors.InkElevated,
                    )
                    progress.current?.takeIf { it.isNotBlank() }?.let { current ->
                        Text(
                            current,
                            color = MisucColors.Muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                } else {
                    MisucField(
                        value = state.importUrl,
                        onValueChange = onImportUrl,
                        placeholder = "https://open.spotify.com/playlist/…",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    MisucPrimaryButton(
                        text = if (state.importBusy) "Проверяем ссылку…" else "Импортировать",
                        onClick = onImportStart,
                        enabled = !state.importBusy && state.importUrl.isNotBlank(),
                    )
                }
                state.importMessage?.let { message ->
                    Text(
                        message,
                        color = MisucColors.Muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (progress != null || state.importMessage != null) {
                    TextButton(onClick = onImportDismiss) {
                        Text("Скрыть", color = MisucColors.Teal)
                    }
                }
            }
        }
        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                liked = track.id in state.likedIds,
                onPlay = { onPlay(tracks, tracks.indexOf(track)) },
                onLike = { onLike(track) },
                onArtist = { onArtist(track.artistId) },
                onMore = { onMore(track) },
            )
        }
    }
}
