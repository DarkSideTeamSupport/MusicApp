package com.misuc.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onArtist: () -> Unit,
    onAlbum: (() -> Unit)?,
    onAddToPlaylist: (() -> Unit)? = null,
    onWave: (() -> Unit)? = null,
) {
    if (track == null) return
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.InkElevated,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.padding(bottom = 28.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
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
                        track.artistName,
                        color = MisucColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            MenuItem(Icons.Outlined.PlayArrow, "Слушать", onPlay)
            if (onWave != null) MenuItem(Icons.Outlined.Radio, "Моя волна по треку", onWave)
            if (onAddToPlaylist != null) {
                MenuItem(Icons.AutoMirrored.Outlined.PlaylistAdd, "Добавить в плейлист", onAddToPlaylist)
            }
            MenuItem(
                if (liked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                if (liked) "Убрать из любимых" else "Нравится",
                onLike,
            )
            if (onAlbum != null) MenuItem(Icons.Outlined.Album, "К альбому", onAlbum)
            Text(
                text = "Отмена",
                color = MisucColors.Text,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onDismiss)
                    .padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MisucColors.Text)
        Spacer(Modifier.width(14.dp))
        Text(text = label, color = MisucColors.Text, fontSize = 16.sp)
    }
}
