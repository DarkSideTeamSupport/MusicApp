package com.misuc.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.GlassPanel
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

    ScreenBackground(glow = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
            }
            Text("Загрузить трек", color = MisucColors.Text, fontSize = 32.sp, fontWeight = FontWeight.Black)
            Text(
                "MP3, M4A, AAC, FLAC, OGG или WAV до 50 МБ",
                color = MisucColors.Muted,
                modifier = Modifier.padding(top = 6.dp, bottom = 18.dp),
            )
            if (!state.loggedIn) {
                GlassPanel(Modifier.fillMaxWidth(), radius = 28.dp) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Чтобы загрузить трек, войдите в аккаунт.", color = MisucColors.Text)
                        Spacer(Modifier.height(14.dp))
                        MisucPrimaryButton(text = "Войти", onClick = onAuth)
                    }
                }
                return@ScreenBackground
            }
            GlassPanel(Modifier.fillMaxWidth(), radius = 28.dp) {
                Column(Modifier.padding(18.dp)) {
                    OutlinedButton(onClick = { picker.launch("audio/*") }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text(if (uri == null) "Выбрать аудиофайл" else "Файл выбран", color = MisucColors.Teal)
                    }
                    Spacer(Modifier.height(12.dp))
                    MisucField(value = title, onValueChange = { title = it }, label = "Название")
                    Spacer(Modifier.height(12.dp))
                    MisucField(value = artist, onValueChange = { artist = it }, label = "Артист")
                    Spacer(Modifier.height(12.dp))
                    MisucField(value = album, onValueChange = { album = it }, label = "Альбом")
                    error?.let { Text(it, color = MisucColors.Heart, modifier = Modifier.padding(top = 8.dp)) }
                    state.uploadMessage?.let { Text(it, color = MisucColors.Gold, modifier = Modifier.padding(top = 8.dp)) }
                    Spacer(Modifier.height(16.dp))
                    if (state.uploadBusy) {
                        CircularProgressIndicator(color = MisucColors.Teal, modifier = Modifier.padding(vertical = 8.dp))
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
                }
            }
        }
    }
}
