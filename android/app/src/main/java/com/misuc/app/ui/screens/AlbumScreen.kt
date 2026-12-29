package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Album
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.CoverArt
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun AlbumScreen(
    albumId: String,
    state: CatalogState,
    loadAlbum: suspend (String) -> Album?,
    tracks: List<Track>,
    onBack: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
) {
    var album by remember { mutableStateOf<Album?>(null) }
    LaunchedEffect(albumId) { album = loadAlbum(albumId) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(MisucColors.InkElevated, MisucColors.Ink)))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
                }
                CoverArt(seed = albumId, size = 228.dp, radius = 22.dp)
                Text(
                    album?.title ?: "Альбом",
                    color = MisucColors.Text,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(top = 16.dp),
                )
                Text(
                    album?.artistName ?: "",
                    color = MisucColors.Gold,
                    modifier = Modifier
                        .clickable { album?.artistId?.let(onArtist) }
                        .padding(top = 6.dp),
                )
                Box(
                    modifier = Modifier
                        .padding(top = 18.dp, bottom = 8.dp)
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MisucColors.Gold)
                        .clickable { if (tracks.isNotEmpty()) onPlay(tracks, 0) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink, modifier = Modifier.size(34.dp))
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
