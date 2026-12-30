package com.misuc.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.data.model.WaveSettings
import com.misuc.app.ui.theme.MisucColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaveSettingsSheet(
    settings: WaveSettings,
    onChange: (WaveSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.InkElevated,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Настроить волну",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Закрыть", tint = MisucColors.Muted)
                }
            }
            SectionLabel("ПО ЗАНЯТИЮ")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Pill("Просыпаюсь", settings.occupation == "waking", Modifier.weight(1f)) {
                    onChange(settings.copy(occupation = toggle(settings.occupation, "waking")))
                }
                Pill("В дороге", settings.occupation == "road", Modifier.weight(1f)) {
                    onChange(settings.copy(occupation = toggle(settings.occupation, "road")))
                }
                Pill("Работаю", settings.occupation == "work", Modifier.weight(1f)) {
                    onChange(settings.copy(occupation = toggle(settings.occupation, "work")))
                }
            }
            SectionLabel("ПО ХАРАКТЕРУ")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CharacterButton("Любимое", Icons.Filled.Favorite, Color(0xFFFF6B81), settings.character == "favorite") {
                    onChange(settings.copy(character = toggle(settings.character, "favorite")))
                }
                CharacterButton("Незнакомое", Icons.Filled.Star, MisucColors.Gold, settings.character == "unknown") {
                    onChange(settings.copy(character = toggle(settings.character, "unknown")))
                }
                CharacterButton("Популярное", Icons.Filled.Bolt, MisucColors.Muted, settings.character == "popular") {
                    onChange(settings.copy(character = toggle(settings.character, "popular")))
                }
            }
            SectionLabel("ПОД НАСТРОЕНИЕ")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                MoodButton("Бодрое", Color(0xFFFF9F43), settings.mood == "energetic") {
                    onChange(settings.copy(mood = toggle(settings.mood, "energetic")))
                }
                MoodButton("Весёлое", Color(0xFF7DCE6A), settings.mood == "cheerful") {
                    onChange(settings.copy(mood = toggle(settings.mood, "cheerful")))
                }
                MoodButton("Спокойное", Color(0xFF5EC8E5), settings.mood == "calm") {
                    onChange(settings.copy(mood = toggle(settings.mood, "calm")))
                }
                MoodButton("Грустное", Color(0xFF6C7CFF), settings.mood == "sad") {
                    onChange(settings.copy(mood = toggle(settings.mood, "sad")))
                }
            }
            SectionLabel("ПО ЯЗЫКУ")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Pill("Русский", settings.language == "ru", Modifier.weight(1f)) {
                    onChange(settings.copy(language = toggle(settings.language, "ru")))
                }
                Pill("Иностранный", settings.language == "foreign", Modifier.weight(1f)) {
                    onChange(settings.copy(language = toggle(settings.language, "foreign")))
                }
                Pill("Без слов", settings.language == "instrumental", Modifier.weight(1f)) {
                    onChange(settings.copy(language = toggle(settings.language, "instrumental")))
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "Сбросить",
                color = MisucColors.Gold,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable { onChange(WaveSettings()) }
                    .padding(8.dp),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = MisucColors.Muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
    )
}

@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MisucColors.Gold else MisucColors.Card)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (selected) MisucColors.Ink else MisucColors.Text,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CharacterButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (selected) tint.copy(alpha = 0.22f) else MisucColors.Card),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(30.dp))
        }
        Text(label, color = MisucColors.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun MoodButton(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (selected) Modifier.padding(0.dp) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                )
            }
        }
        Text(label, color = MisucColors.Text, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

private fun toggle(current: String?, value: String): String? = if (current == value) null else value
