package com.misuc.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.theme.MisucColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackMenu(
    track: Track?,
    liked: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onArtist: () -> Unit,
    onAlbum: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)? = null,
) {
    if (track == null) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.InkElevated,
    ) {
        Column(Modifier.padding(bottom = 28.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CoverArt(seed = track.id, size = 56.dp, radius = 12.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(track.title, color = MisucColors.Text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(
                        track.artistName,
                        color = MisucColors.Gold,
                        modifier = Modifier.clickable(onClick = onArtist).padding(top = 2.dp),
                    )
                }
            }
            MenuItem("Слушать", onPlay)
            MenuItem(if (liked) "Убрать из любимых" else "Мне нравится", onLike)
            if (onAddToPlaylist != null) MenuItem("Добавить в плейлист", onAddToPlaylist)
            MenuItem("Перейти к артисту", onArtist)
            if (onAlbum != null) MenuItem("Перейти к альбому", onAlbum)
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = MisucColors.Text,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    )
}
