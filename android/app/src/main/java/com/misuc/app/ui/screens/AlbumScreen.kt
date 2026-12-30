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
import androidx.compose.ui.graphics.Color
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
                    .background(Brush.verticalGradient(listOf(Color(0xFF24180E), MisucColors.Ink)))
                    .padding(16.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
                }
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CoverArt(seed = albumId, size = 240.dp, radius = 24.dp)
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            album?.title ?: "Альбом",
                            color = MisucColors.Text,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            album?.artistName ?: "",
                            color = MisucColors.Muted,
                            modifier = Modifier
                                .clickable { album?.artistId?.let(onArtist) }
                                .padding(top = 4.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MisucColors.Gold)
                            .clickable { if (tracks.isNotEmpty()) onPlay(tracks, 0) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink, modifier = Modifier.size(30.dp))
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
