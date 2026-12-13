package com.clickora.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF101318)
private val Panel = Color(0xFF1B212A)
private val Silver = Color(0xFFD8E0EA)
private val Muted = Color(0xFF8F9BAA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("clickora", MODE_PRIVATE)
        setContent {
            var target by remember { mutableStateOf(prefs.getString("target", "") ?: "") }
            var apiId by remember { mutableStateOf(SecureTelegramCredentials.load(this@MainActivity)?.first ?: "") }
            var apiHash by remember { mutableStateOf("") }
            var credentialsSaved by remember { mutableStateOf(SecureTelegramCredentials.hasSaved(this@MainActivity)) }
            var credentialsMessage by remember { mutableStateOf("") }
            var phone by remember { mutableStateOf("") }
            var code by remember { mutableStateOf("") }
            var password by remember { mutableStateOf("") }
            val telegramState by TelegramRuntime.state.collectAsState()

            LaunchedEffect(credentialsSaved) {
                if (credentialsSaved) TelegramRuntime.start(this@MainActivity)
            }

            MaterialTheme(colorScheme = darkColorScheme(
                background = Bg, surface = Panel, primary = Silver,
                onPrimary = Bg, onBackground = Color(0xFFF3F6FA),
                onSurface = Color(0xFFF3F6FA), secondary = Muted
            )) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).background(
                                    Brush.linearGradient(listOf(Silver, Color(0xFF778493))),
                                    RoundedCornerShape(15.dp)
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("C", color = Bg, fontSize = 29.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("CLICKORA", fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, fontSize = 20.sp)
                                Text("SMART TEXT AUTOMATION", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp)
                            }
                            Icon(Icons.Rounded.Bolt, null, tint = Silver, modifier = Modifier.size(26.dp))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Автоматизация касаний", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text("Локальная автоматизация и подключение Telegram через TDLib.", color = Muted, fontSize = 14.sp)
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Search, null, tint = Silver)
                                    Spacer(Modifier.width(9.dp))
                                    Text("ЦЕЛЕВОЙ ТЕКСТ", fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 12.sp)
                                }
                                OutlinedTextField(
                                    value = target,
                                    onValueChange = { target = it; prefs.edit().putString("target", it).apply() },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text("Например: Продолжить") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
                                )
                                Text("Будет нажиматься только точное совпадение текста.", color = Muted, fontSize = 12.sp)
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AccessibilityNew, null, tint = Silver)
                                    Spacer(Modifier.width(9.dp))
                                    Text("СЛУЖБА ДОСТУПНОСТИ", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                                }
                                Text("Разрешение включается вручную в настройках специальных возможностей Android.", color = Muted, fontSize = 13.sp)
                                Button(
                                    onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                ) {
                                    Icon(Icons.Rounded.Settings, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Открыть настройки Android", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Security, null, tint = Silver)
                                    Spacer(Modifier.width(9.dp))
                                    Text("TELEGRAM · TDLib", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                                    Spacer(Modifier.weight(1f))
                                    if (credentialsSaved) Text("API СОХРАНЁН", color = Color(0xFF8FC7A5), fontSize = 10.sp)
                                }
                                Text(
                                    "Укажи API ID и API Hash своего приложения Telegram. Hash сохраняется в зашифрованном виде на устройстве.",
                                    color = Muted, fontSize = 12.sp
                                )
                                OutlinedTextField(
                                    value = apiId,
                                    onValueChange = { apiId = it.filter(Char::isDigit) },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("API ID") },
                                    placeholder = { Text("Например: 12345678") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = apiHash,
                                    onValueChange = { apiHash = it.trim() },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("API Hash") },
                                    placeholder = { Text(if (credentialsSaved) "Оставь пустым, чтобы использовать сохранённый" else "Вставь API Hash") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Button(
                                    onClick = {
                                        try {
                                            if (apiHash.isNotBlank()) {
                                                SecureTelegramCredentials.save(this@MainActivity, apiId, apiHash)
                                                apiHash = ""
                                                credentialsSaved = true
                                                credentialsMessage = "API-данные зашифрованы и сохранены."
                                            }
                                            TelegramRuntime.start(this@MainActivity)
                                        } catch (e: Exception) {
                                            credentialsMessage = e.message ?: "Не удалось подключиться."
                                        }
                                    },
                                    enabled = apiId.isNotBlank() && (apiHash.isNotBlank() || credentialsSaved),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                ) {
                                    Icon(Icons.Rounded.Link, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Подключить Telegram", fontWeight = FontWeight.Bold)
                                }
                                if (credentialsMessage.isNotBlank()) Text(credentialsMessage, color = Muted, fontSize = 11.sp)
                                Text(telegramState.status, color = if (telegramState.authorized) Color(0xFF8FC7A5) else Silver, fontSize = 13.sp)

                                if (telegramState.needsPhone) {
                                    OutlinedTextField(
                                        value = phone, onValueChange = { phone = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Номер телефона с кодом страны") },
                                        placeholder = { Text("+49…") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(
                                        onClick = { TelegramRuntime.submitPhone(phone) },
                                        enabled = phone.trim().length >= 7,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                    ) { Text("Получить код") }
                                }

                                if (telegramState.needsCode) {
                                    OutlinedTextField(
                                        value = code, onValueChange = { code = it.filter(Char::isDigit) },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Код подтверждения") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(
                                        onClick = { TelegramRuntime.submitCode(code) },
                                        enabled = code.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                    ) { Text("Подтвердить код") }
                                }

                                if (telegramState.needsPassword) {
                                    OutlinedTextField(
                                        value = password, onValueChange = { password = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Пароль двухэтапной проверки") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    Button(
                                        onClick = { TelegramRuntime.submitPassword(password); password = "" },
                                        enabled = password.isNotBlank(),
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                    ) { Text("Войти") }
                                }

                                if (telegramState.authorized) {
                                    Text("Сессия Telegram сохранена локально. При следующем запуске Clickora попробует восстановить вход.", color = Muted, fontSize = 12.sp)
                                }
                                if (credentialsSaved) {
                                    TextButton(onClick = {
                                        SecureTelegramCredentials.clear(this@MainActivity)
                                        credentialsSaved = false
                                        apiId = ""
                                        apiHash = ""
                                        credentialsMessage = "API-данные удалены. Локальная TDLib-сессия не удаляется этим действием."
                                    }) { Text("Удалить сохранённые API-данные", color = Muted) }
                                }
                            }
                        }

                        Text(
                            "Коды и пароль вводятся только в Clickora. Не отправляй их в чат.",
                            color = Muted, fontSize = 11.sp
                        )
                        Text(
                            "CLICKORA  •  VERSION 1.1.0",
                            color = Color(0xFF647180), fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }
                }
            }
        }
    }
}
