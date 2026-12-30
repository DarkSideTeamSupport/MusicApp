package com.misuc.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.BuildConfig
import com.misuc.app.ui.CatalogState
import com.misuc.app.ui.components.MisucPrimaryButton
import com.misuc.app.ui.components.ScreenBackground
import com.misuc.app.ui.theme.MisucColors

@Composable
fun ProfileScreen(
    state: CatalogState,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onAutoDownload: (Boolean) -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onClearDownloads: () -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }

    ScreenBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = MisucColors.Text,
                    )
                }
                Text(
                    "Профиль",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 28.sp,
                )
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(MisucColors.Card)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Filled.Person,
                    contentDescription = null,
                    tint = MisucColors.Gold,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MisucColors.Field)
                        .padding(16.dp),
                )
                Text(
                    text = state.userName ?: "Гость",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Text(
                    text = when {
                        state.loggedIn && !state.userEmail.isNullOrBlank() -> state.userEmail
                        state.loggedIn -> "Вы вошли в аккаунт"
                        else -> "Войдите, чтобы сохранять любимое и плейлисты"
                    },
                    color = MisucColors.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(16.dp))
                if (state.loggedIn) {
                    MisucPrimaryButton(
                        text = "Выйти",
                        onClick = { confirmLogout = true },
                        containerColor = MisucColors.Field,
                        contentColor = MisucColors.Text,
                    )
                } else {
                    MisucPrimaryButton(text = "Войти", onClick = onLogin)
                }
            }

            SectionLabel("Скачивание")
            SettingsCard {
                ToggleRow(
                    title = "Автоскачивание любимых",
                    subtitle = "Сохранять треки из избранного на устройство и играть их локально",
                    checked = state.autoDownloadLikes,
                    onCheckedChange = onAutoDownload,
                )
                ToggleRow(
                    title = "Только по Wi-Fi",
                    subtitle = "Не качать любимые треки через мобильную сеть",
                    checked = state.downloadWifiOnly,
                    onCheckedChange = onWifiOnly,
                )
                InfoRow("Скачано треков", state.downloadedCount.toString())
                ActionRow(
                    title = if (state.downloadBusy) "Скачиваю любимые..." else "Очистить скачанные треки",
                    enabled = !state.downloadBusy && state.downloadedCount > 0,
                    onClick = { confirmClear = true },
                )
            }

            SectionLabel("Приложение")
            SettingsCard {
                InfoRow("Версия", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                ActionRow(
                    title = "Проверить обновление",
                    enabled = !state.updateBusy,
                    onClick = onCheckUpdate,
                )
                if (!state.updateVersionName.isNullOrBlank() && !state.updateApkUrl.isNullOrBlank()) {
                    ActionRow(
                        title = "Установить ${state.updateVersionName}",
                        enabled = true,
                        onClick = onInstallUpdate,
                    )
                }
            }

            state.profileMessage?.let { message ->
                Text(
                    text = message,
                    color = MisucColors.Gold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = MisucColors.Card,
            title = { Text("Очистить скачанные треки", color = MisucColors.Text) },
            text = {
                Text(
                    "Файлы любимых треков будут удалены с устройства. Повторно их можно скачать из избранного.",
                    color = MisucColors.Muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        onClearDownloads()
                    },
                ) { Text("Очистить скачанные треки", color = MisucColors.Heart) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Отмена", color = MisucColors.Muted)
                }
            },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            containerColor = MisucColors.Card,
            title = { Text("Выйти из аккаунта", color = MisucColors.Text) },
            text = { Text("Сессия на этом устройстве будет закрыта.", color = MisucColors.Muted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    },
                ) { Text("Выйти из аккаунта", color = MisucColors.Heart) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("Отмена", color = MisucColors.Muted)
                }
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MisucColors.Muted,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MisucColors.Card)
            .padding(vertical = 6.dp),
        content = { content() },
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics {
                role = Role.Switch
                contentDescription = title
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = MisucColors.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MisucColors.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MisucColors.Ink,
                checkedTrackColor = MisucColors.Gold,
                uncheckedThumbColor = MisucColors.Muted,
                uncheckedTrackColor = MisucColors.Field,
            ),
        )
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = MisucColors.Text, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(value, color = MisucColors.Muted, fontSize = 15.sp)
    }
}

@Composable
private fun ActionRow(title: String, enabled: Boolean, onClick: () -> Unit) {
    Text(
        text = title,
        color = if (enabled) MisucColors.Teal else MisucColors.Muted,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}
