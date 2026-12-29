package com.misuc.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.misuc.app.ui.theme.MisucColors

@Composable
fun UpdateDialog(
    versionName: String,
    message: String,
    onUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MisucColors.Card,
        title = { Text("Доступно обновление", color = MisucColors.Text) },
        text = {
            Text(
                text = message.ifBlank { "Вышла версия $versionName. Обновить приложение?" },
                color = MisucColors.Muted,
            )
        },
        confirmButton = {
            TextButton(onClick = onUpdate) {
                Text("Обновить", color = MisucColors.Teal)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Позже", color = MisucColors.Muted)
            }
        },
    )
}
