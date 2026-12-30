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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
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
import com.misuc.app.data.model.ImportJobUi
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
    onImportDismissJob: (String) -> Unit = {},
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
                    "Ссылка на плейлист Spotify или Яндекс.Музыки. Можно добавить сразу несколько — качаются в фоне",
                    color = MisucColors.Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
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
                state.imports.forEach { job ->
                    ImportJobRow(job = job, onDismiss = { onImportDismissJob(job.id) })
                }
                state.importMessage?.let { message ->
                    Text(
                        message,
                        color = MisucColors.Gold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.imports.isNotEmpty()) {
                    TextButton(onClick = onImportDismiss) {
                        Text("Скрыть все", color = MisucColors.Teal)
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

@Composable
private fun ImportJobRow(job: ImportJobUi, onDismiss: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (job.running) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MisucColors.Teal,
                    strokeWidth = 2.dp,
                )
            } else {
                Icon(
                    imageVector = if (job.jobFailed) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (job.jobFailed) MisucColors.Heart else MisucColors.Teal,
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
                color = MisucColors.Teal,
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
