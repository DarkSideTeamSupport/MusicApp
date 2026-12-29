package com.misuc.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.misuc.app.ui.components.GlassPanel
import com.misuc.app.ui.components.MisucField
import com.misuc.app.ui.components.MisucPrimaryButton
import com.misuc.app.ui.components.ScreenBackground
import com.misuc.app.ui.theme.MisucColors

@Composable
fun AuthScreen(
    onBack: () -> Unit,
    onLogin: (String, String, (String?) -> Unit) -> Unit,
    onRegister: (String, String, String, (String?) -> Unit) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var registerMode by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ScreenBackground(glow = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад", tint = MisucColors.Text)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    "MISUC",
                    color = MisucColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (registerMode) "Создайте аккаунт" else "С возвращением",
                    color = MisucColors.Text,
                    fontWeight = FontWeight.Black,
                    fontSize = 34.sp,
                    lineHeight = 38.sp,
                )
                Text(
                    if (registerMode) "Загружайте треки и собирайте свою волну" else "Войдите, чтобы продолжить слушать",
                    color = MisucColors.Muted,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
                )
                GlassPanel(modifier = Modifier.fillMaxWidth(), radius = 28.dp) {
                    Column(Modifier.padding(18.dp)) {
                        if (registerMode) {
                            MisucField(value = name, onValueChange = { name = it }, label = "Имя")
                            Spacer(Modifier.height(12.dp))
                        }
                        MisucField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                        Spacer(Modifier.height(12.dp))
                        MisucField(
                            value = password,
                            onValueChange = { password = it },
                            label = "Пароль",
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailing = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (passwordVisible) "Скрыть пароль" else "Показать пароль",
                                        tint = MisucColors.Muted,
                                    )
                                }
                            },
                        )
                        error?.let {
                            Text(it, color = MisucColors.Heart, modifier = Modifier.padding(top = 10.dp), fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(18.dp))
                        MisucPrimaryButton(
                            text = if (registerMode) "Создать аккаунт" else "Войти",
                            onClick = {
                                val problem = validateAuth(registerMode, email, password, name)
                                if (problem != null) {
                                    error = problem
                                } else if (registerMode) {
                                    onRegister(email, password, name) { error = it; if (it == null) onBack() }
                                } else {
                                    onLogin(email, password) { error = it; if (it == null) onBack() }
                                }
                            },
                        )
                        TextButton(
                            onClick = { registerMode = !registerMode; error = null },
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        ) {
                            Text(
                                if (registerMode) "Уже есть аккаунт" else "Нет аккаунта",
                                color = MisucColors.Gold,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

private fun validateAuth(registerMode: Boolean, email: String, password: String, name: String): String? {
    if (registerMode && name.trim().length < 2) return "Укажите имя"
    if (!email.contains("@") || email.trim().length < 5) return "Укажите корректный email"
    if (password.length < 6) return "Пароль должен быть не короче 6 символов"
    return null
}

