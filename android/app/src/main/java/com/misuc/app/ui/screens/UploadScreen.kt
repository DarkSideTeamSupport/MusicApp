package com.misuc.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.CircularProgressIndicator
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
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.MisucField
import com.misuc.app.ui.components.MisucPrimaryButton
import com.misuc.app.ui.components.ScreenBackground
import com.misuc.app.ui.theme.MisucColors

@Composable
fun UploadScreen(
    state: CatalogState,
    fileTitle: (Uri) -> String,
    onBack: () -> Unit,
    onAuth: () -> Unit,
    onUpload: (Uri, String, String, String, (String?) -> Unit) -> Unit,
) {
    var uri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var album by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked ->
        if (picked != null) {
            uri = picked
            if (title.isBlank()) title = fileTitle(picked)
        }
    }

    ScreenBackground(glow = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
            }
            Text("Загрузка трека", color = MisucColors.Text, fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text(
                "Поддерживаемые форматы:\nMP3, M4A, AAC, FLAC, OGG, WAV\nдо 50 МБ",
                color = MisucColors.Muted,
                modifier = Modifier.padding(top = 8.dp, bottom = 18.dp),
            )
            if (!state.loggedIn) {
                Text("Чтобы загрузить трек, войдите в аккаунт.", color = MisucColors.Text)
                Spacer(Modifier.height(14.dp))
                MisucPrimaryButton(text = "Войти", onClick = onAuth)
                return@ScreenBackground
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, MisucColors.Hairline, RoundedCornerShape(22.dp))
                    .clickable { picker.launch("audio/*") },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, tint = MisucColors.Text)
                Text(
                    if (uri == null) "Выбрать файл" else "Файл выбран",
                    color = MisucColors.Text,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            MisucField(value = title, onValueChange = { title = it }, placeholder = "Название трека")
            Spacer(Modifier.height(12.dp))
            MisucField(value = artist, onValueChange = { artist = it }, placeholder = "Исполнитель")
            Spacer(Modifier.height(12.dp))
            MisucField(value = album, onValueChange = { album = it }, placeholder = "Альбом")
            error?.let { Text(it, color = MisucColors.Heart, modifier = Modifier.padding(top = 8.dp)) }
            state.uploadMessage?.let { Text(it, color = MisucColors.Gold, modifier = Modifier.padding(top = 8.dp)) }
            Spacer(Modifier.height(16.dp))
            if (state.uploadBusy) {
                CircularProgressIndicator(color = MisucColors.Gold, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                MisucPrimaryButton(
                    text = "Загрузить",
                    onClick = {
                        val file = uri
                        when {
                            file == null -> error = "Сначала выберите файл"
                            title.isBlank() || artist.isBlank() -> error = "Укажите название и артиста"
                            else -> onUpload(file, title, artist, album) { error = it }
                        }
                    },
                )
            }
            if (!state.loggedIn) {
                Text("Нужно войти в аккаунт", color = MisucColors.Muted, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
}
