package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Link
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
import com.misuc.app.data.model.ImportJobUi
import com.misuc.app.data.model.Playlist
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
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
    onImportDismissJob: (String) -> Unit = {},
    onPlaylistTitle: (String) -> Unit = {},
    onCreatePlaylist: () -> Unit = {},
    onPlayPlaylist: (Playlist) -> Unit = {},
) {
    val tracks = state.feed?.tracks.orEmpty()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Коллекция",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 30.sp,
                    modifier = Modifier.padding(start = 8.dp).weight(1f),
                )
                IconButton(onClick = onSearch) {
                    Icon(Icons.Filled.Search, contentDescription = "Поиск", tint = MisucColors.Text)
                }
                IconButton(onClick = onAuth) {
                    Icon(Icons.Filled.Person, contentDescription = "Профиль", tint = MisucColors.Text)
                }
            }
        }
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(MisucColors.Card, ColorHero)))
                    .clickable(onClick = onPlayWave)
                    .padding(18.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.CenterStart).padding(end = 72.dp)) {
                    Text("Моя музыка", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                    Text("в одном месте", color = MisucColors.Muted, modifier = Modifier.padding(top = 4.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MisucColors.Gold)
                        .clickable(onClick = onPlayWave),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink)
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Плейлисты", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Text("Смотреть все", color = MisucColors.Muted, fontSize = 13.sp)
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "create") {
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .height(148.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .border(1.dp, MisucColors.Hairline, RoundedCornerShape(20.dp))
                            .background(MisucColors.Card)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MisucColors.Text, modifier = Modifier.size(28.dp))
                        Text("Создать\nплейлист", color = MisucColors.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                items(state.playlists, key = { it.id }) { playlist ->
                    Column(
                        modifier = Modifier.width(132.dp).clickable { onPlayPlaylist(playlist) },
                    ) {
                        CoverArt(seed = playlist.id, size = 132.dp, radius = 18.dp)
                        Text(
                            playlist.title,
                            color = MisucColors.Text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Text("${playlist.trackCount} треков", color = MisucColors.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                MisucField(
                    value = state.collectionPlaylistTitle,
                    onValueChange = onPlaylistTitle,
                    placeholder = "Название плейлиста",
                )
                Spacer(Modifier.height(10.dp))
                MisucPrimaryButton(
                    text = if (state.playlistBusy) "Создаём…" else "Создать плейлист",
                    onClick = onCreatePlaylist,
                    enabled = !state.playlistBusy && state.collectionPlaylistTitle.trim().isNotEmpty(),
                )
                if (!state.loggedIn) {
                    Text(
                        "Чтобы сохранять плейлисты, войдите в аккаунт",
                        color = MisucColors.Muted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp).clickable(onClick = onAuth),
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MisucColors.Card)
                    .clickable(onClick = onLikes)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MisucColors.Heart.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = MisucColors.Heart)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Мне нравится", color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("${state.likedTracks.size} треков", color = MisucColors.Muted, fontSize = 13.sp)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Link, contentDescription = null, tint = MisucColors.Gold)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Импорт по ссылке", color = MisucColors.Text, fontWeight = FontWeight.Bold)
                        Text("Spotify · Яндекс Музыка", color = MisucColors.Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                MisucField(
                    value = state.importUrl,
                    onValueChange = onImportUrl,
                    placeholder = "https://open.spotify.com/playlist/…",
                )
                Spacer(Modifier.height(10.dp))
                MisucPrimaryButton(
                    text = if (state.importBusy) "Проверяем ссылку…" else "Импортировать",
                    onClick = onImportStart,
                    enabled = !state.importBusy && state.importUrl.isNotBlank(),
                )
                state.imports.forEach { job ->
                    ImportJobRow(job = job, onDismiss = { onImportDismissJob(job.id) })
                }
                state.importMessage?.let { message ->
                    Text(message, color = MisucColors.Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
                if (state.imports.isNotEmpty()) {
                    TextButton(onClick = onImportDismiss) {
                        Text("Скрыть все", color = MisucColors.Teal)
                    }
                }
            }
        }
        item {
            Text(
                "Загрузить трек",
                color = MisucColors.Gold,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clickable(onClick = onUpload),
            )
        }
        item { SectionTitle("Каталог") }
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

private val ColorHero = androidx.compose.ui.graphics.Color(0xFF1A2830)

@Composable
private fun ImportJobRow(job: ImportJobUi, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (job.running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MisucColors.Gold,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = if (job.jobFailed) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (job.jobFailed) MisucColors.Heart else MisucColors.Gold,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = job.title.ifBlank { "Плейлист" },
                    color = MisucColors.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = importStatusText(job),
                    color = MisucColors.Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Скрыть", tint = MisucColors.Muted)
            }
        }
        if (job.running && job.total > 0) {
            LinearProgressIndicator(
                progress = { (job.done.toFloat() / job.total).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(4.dp),
                color = MisucColors.Gold,
                trackColor = MisucColors.InkElevated,
            )
            job.current?.takeIf { it.isNotBlank() }?.let { current ->
                Text(
                    text = current,
                    color = MisucColors.Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private fun importStatusText(job: ImportJobUi): String {
    val source = if (job.sourceLabel.isNotBlank()) " · ${job.sourceLabel}" else ""
    return when {
        job.pending -> "Проверяем ссылку…"
        job.running -> "Скачиваем ${job.done} из ${job.total}$source"
        job.jobFailed -> "Импорт не удался"
        else -> buildString {
            append("Готово: добавлено ${job.added} из ${job.total}")
            if (job.skipped > 0) append(", уже были: ${job.skipped}")
            if (job.failed > 0) append(", не найдено: ${job.failed}")
        }
    }
}
