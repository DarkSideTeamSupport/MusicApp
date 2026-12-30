package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun DislikesScreen(
    state: CatalogState,
    onBack: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
    onUndislike: (Track) -> Unit,
) {
    var tab by remember { mutableStateOf("Треки") }
    val tracks = state.dislikedTracks
    val artists = remember(tracks) {
        tracks.groupBy { it.artistId to it.artistName }.entries.map { (key, list) ->
            Triple(key.first, key.second, list.size)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
            }
        }
        Text(
            "Мои дизлайки",
            color = MisucColors.Text,
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        )
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DislikeTab(text = "Треки · ${tracks.size}", selected = tab == "Треки", onClick = { tab = "Треки" })
            DislikeTab(text = "Исполнители", selected = tab == "Исполнители", onClick = { tab = "Исполнители" })
        }
        if (tab == "Треки") {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        liked = track.id in state.likedIds,
                        onPlay = { onPlay(tracks, tracks.indexOf(track).coerceAtLeast(0)) },
                        onLike = { onLike(track) },
                        onArtist = { onArtist(track.artistId) },
                        onMore = {
                            onUndislike(track)
                            onMore(track)
                        },
                    )
                }
                if (tracks.isEmpty()) {
                    item {
                        Text(
                            "Пока нет дизлайков",
                            color = MisucColors.Muted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        )
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(artists, key = { it.first }) { (id, name, count) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onArtist(id) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoverArt(seed = id, size = 52.dp, radius = 26.dp)
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            Text(name, color = MisucColors.Text, fontWeight = FontWeight.SemiBold)
                            Text("$count треков", color = MisucColors.Muted, fontSize = 13.sp)
                        }
                    }
                }
                if (artists.isEmpty()) {
                    item {
                        Text(
                            "Пока нет дизлайков",
                            color = MisucColors.Muted,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DislikeTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MisucColors.Text else MisucColors.Card)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            color = if (selected) MisucColors.Ink else MisucColors.Text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
        )
    }
}
