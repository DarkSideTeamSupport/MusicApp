package com.misuc.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Track
import com.misuc.app.ui.theme.MisucColors

@Composable
fun TrackRow(
    track: Track,
    liked: Boolean,
    onPlay: () -> Unit,
    onLike: () -> Unit,
    onArtist: () -> Unit,
    onMore: () -> Unit,
    showLike: Boolean = true,
    downloaded: Boolean = false,
    downloading: Boolean = false,
    onDownload: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(seed = track.id, size = 52.dp, radius = 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = MisucColors.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artistName,
                color = MisucColors.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (onDownload != null) {
            IconButton(onClick = onDownload, enabled = !downloading) {
                when {
                    downloading -> CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MisucColors.Gold,
                        strokeWidth = 2.dp,
                    )
                    downloaded -> Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = "Скачано",
                        tint = MisucColors.Gold,
                    )
                    else -> Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Скачать",
                        tint = MisucColors.Muted,
                    )
                }
            }
        }
        if (showLike) {
            IconButton(onClick = onLike) {
                Icon(
                    imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Нравится",
                    tint = if (liked) MisucColors.Heart else MisucColors.Muted,
                )
            }
        }
        IconButton(onClick = onMore) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Ещё",
                tint = MisucColors.Muted,
            )
        }
    }
}
