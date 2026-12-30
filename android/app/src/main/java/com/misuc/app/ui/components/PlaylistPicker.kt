package com.misuc.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.Playlist
import com.misuc.app.ui.theme.MisucColors

@Composable
fun PlaylistPicker(
    trackTitle: String?,
    playlists: List<Playlist>,
    busy: Boolean,
    newTitle: String,
    onNewTitle: (String) -> Unit,
    onCreate: () -> Unit,
    onSelect: (Playlist) -> Unit,
    onDismiss: () -> Unit,
) {
    if (trackTitle == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.Card,
        title = { Text("Добавить в плейлист", color = MisucColors.Text, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 400.dp)) {
                Text(
                    trackTitle,
                    color = MisucColors.Muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                MisucField(
                    value = newTitle,
                    onValueChange = onNewTitle,
                    placeholder = "Название нового плейлиста",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                MisucPrimaryButton(
                    text = if (busy) "Создаём…" else "Создать и добавить",
                    onClick = onCreate,
                    enabled = !busy && newTitle.trim().isNotEmpty(),
                )
                Spacer(Modifier.height(12.dp))
                if (playlists.isEmpty()) {
                    Text(
                        "Или выберите существующий плейлист — пока их нет",
                        color = MisucColors.Muted,
                        fontSize = 12.sp,
                    )
                } else {
                    Text("Ваши плейлисты", color = MisucColors.Muted, fontSize = 12.sp)
                    LazyColumn(modifier = Modifier.padding(top = 4.dp)) {
                        items(playlists, key = { it.id }) { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !busy) { onSelect(playlist) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = MisucColors.Gold,
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    playlist.title,
                                    color = MisucColors.Text,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = MisucColors.Teal)
            }
        },
    )
}

