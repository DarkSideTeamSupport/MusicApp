package com.misuc.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.MisucChip
import com.misuc.app.ui.components.TrackRow
import com.misuc.app.ui.theme.MisucColors

@Composable
fun LikesScreen(
    state: CatalogState,
    onBack: () -> Unit,
    onPlay: (List<Track>, Int) -> Unit,
    onLike: (Track) -> Unit,
    onMore: (Track) -> Unit,
    onArtist: (String) -> Unit,
) {
    var filter by remember { mutableStateOf("Все") }
    val tracks = when (filter) {
        "Бодрое" -> state.likedTracks.filter { it.durationSec in 1..210 }
        "Вечер" -> state.likedTracks.filter { it.durationSec > 210 }
        "Инди" -> state.likedTracks.filter { it.artistName.contains("Kite", true) || it.durationSec % 2 == 0 }
        else -> state.likedTracks
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MisucColors.Ink),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF1A120C), MisucColors.Ink))),
            ) {
                IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
                }
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 28.dp)
                        .size(150.dp),
                ) {
                    val path = Path().apply {
                        moveTo(size.width * 0.5f, size.height * 0.82f)
                        cubicTo(size.width * 0.12f, size.height * 0.58f, size.width * 0.08f, size.height * 0.28f, size.width * 0.32f, size.height * 0.22f)
                        cubicTo(size.width * 0.44f, size.height * 0.18f, size.width * 0.5f, size.height * 0.32f, size.width * 0.5f, size.height * 0.38f)
                        cubicTo(size.width * 0.5f, size.height * 0.32f, size.width * 0.56f, size.height * 0.18f, size.width * 0.68f, size.height * 0.22f)
                        cubicTo(size.width * 0.92f, size.height * 0.28f, size.width * 0.88f, size.height * 0.58f, size.width * 0.5f, size.height * 0.82f)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.linearGradient(listOf(Color(0xFFFFE0B0), MisucColors.Gold, Color(0xFF8A4A18))),
                    )
                    drawPath(path = path, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 3.dp.toPx()))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f),
                        radius = size.minDimension * 0.18f,
                        center = Offset(size.width * 0.38f, size.height * 0.36f),
                    )
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Мне нравится", color = MisucColors.Text, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("${tracks.size} треков", color = MisucColors.Muted)
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MisucColors.Gold)
                            .clickable { if (tracks.isNotEmpty()) onPlay(tracks, 0) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать", tint = MisucColors.Ink)
                    }
                }
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(listOf("Все", "Бодрое", "Вечер", "Инди")) { chip ->
                    MisucChip(text = chip, selected = filter == chip, onClick = { filter = chip })
                }
            }
        }
        items(tracks, key = { it.id }) { track ->
            TrackRow(
                track = track,
                liked = true,
                onPlay = { onPlay(tracks, tracks.indexOf(track)) },
                onLike = { onLike(track) },
                onArtist = { onArtist(track.artistId) },
                onMore = { onMore(track) },
            )
        }
        if (tracks.isEmpty()) {
            item {
                Text(
                    "Пока нет любимых треков",
                    color = MisucColors.Muted,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                )
            }
        }
    }
}
