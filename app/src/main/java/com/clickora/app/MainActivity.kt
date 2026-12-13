package com.clickora.app

import android.content.Intent
import android.net.Uri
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
            var enabled by remember { mutableStateOf(false) }
            var apiId by remember { mutableStateOf(SecureTelegramCredentials.load(this@MainActivity)?.first ?: "") }
            var apiHash by remember { mutableStateOf("") }
            var credentialsSaved by remember { mutableStateOf(SecureTelegramCredentials.hasSaved(this@MainActivity)) }
            var credentialsMessage by remember { mutableStateOf("") }
            MaterialTheme(colorScheme = darkColorScheme(
                background = Bg, surface = Panel, primary = Silver,
                onPrimary = Bg, onBackground = Color(0xFFF3F6FA),
                onSurface = Color(0xFFF3F6FA), secondary = Muted
            )) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(48.dp).background(Brush.linearGradient(listOf(Silver, Color(0xFF778493))), RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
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
                            Text("Находит нужную надпись и нажимает на соответствующий элемент.", color = Muted, fontSize = 14.sp)
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Search, null, tint = Silver)
                                    Spacer(Modifier.width(9.dp))
                                    Text("ЦЕЛЕВОЙ ТЕКСТ", fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 12.sp)
                                }
                                OutlinedTextField(
                                    value = target, onValueChange = { target = it; prefs.edit().putString("target", it).apply() },
                                    modifier = Modifier.fillMaxWidth(), placeholder = { Text("Например: Продолжить") },
                                    singleLine = true, shape = RoundedCornerShape(14.dp),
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
                                Text("Для работы необходимо вручную включить Clickora в настройках специальных возможностей Android.", color = Muted, fontSize = 13.sp)
                                Button(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)) {
                                    Icon(Icons.Rounded.Settings, null); Spacer(Modifier.width(8.dp)); Text("Открыть настройки Android", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Send, null, tint = Silver, modifier = Modifier.size(25.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Telegram", fontWeight = FontWeight.Bold)
                                    Text("Открыть официальное приложение", color = Muted, fontSize = 12.sp)
                                }
                                IconButton(onClick = {
                                    val launch = packageManager.getLaunchIntentForPackage("org.telegram.messenger")
                                    if (launch != null) startActivity(launch)
                                    else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://telegram.org/android")))
                                }) { Icon(Icons.Rounded.OpenInNew, "Открыть Telegram", tint = Silver) }
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Security, null, tint = Silver)
                                    Spacer(Modifier.width(9.dp))
                                    Text("TELEGRAM API", fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                                    Spacer(Modifier.height(4.dp))
                                    if (credentialsSaved) Text("СОХРАНЕНО", color = Color(0xFF8FC7A5), fontSize = 10.sp)
                                }
                                Text("Введи данные своего приложения Telegram. API Hash будет зашифрован Android Keystore и не сохранится в открытом виде.", color = Muted, fontSize = 12.sp)
                                OutlinedTextField(
                                    value = apiId, onValueChange = { apiId = it.filter(Char::isDigit) },
                                    modifier = Modifier.fillMaxWidth(), label = { Text("API ID") },
                                    placeholder = { Text("Например: 12345678") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = apiHash, onValueChange = { apiHash = it.trim() },
                                    modifier = Modifier.fillMaxWidth(), label = { Text("API Hash") },
                                    placeholder = { Text(if (credentialsSaved) "Введи новый Hash для замены" else "Вставь API Hash") },
                                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Button(
                                    onClick = {
                                        try {
                                            SecureTelegramCredentials.save(this@MainActivity, apiId, apiHash)
                                            apiHash = ""
                                            credentialsSaved = true
                                            credentialsMessage = "Данные зашифрованы и сохранены на устройстве."
                                        } catch (e: Exception) {
                                            credentialsMessage = e.message ?: "Не удалось сохранить данные."
                                        }
                                    },
                                    enabled = apiId.isNotBlank() && apiHash.isNotBlank(),
                                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Silver, contentColor = Bg)
                                ) {
                                    Icon(Icons.Rounded.Lock, null); Spacer(Modifier.width(8.dp))
                                    Text("Зашифровать и сохранить", fontWeight = FontWeight.Bold)
                                }
                                if (credentialsMessage.isNotBlank()) Text(credentialsMessage, color = Muted, fontSize = 11.sp)
                                if (credentialsSaved) {
                                    TextButton(onClick = {
                                        SecureTelegramCredentials.clear(this@MainActivity)
                                        credentialsSaved = false
                                        apiId = ""
                                        apiHash = ""
                                        credentialsMessage = "Сохранённые данные удалены."
                                    }) { Text("Удалить сохранённые данные", color = Muted) }
                                }
                                Text("Важно: это сохраняет API ID и Hash безопасно. Сам вход в аккаунт и TDLib-подключение — следующий этап разработки.", color = Muted, fontSize = 11.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text("ВАЖНО  ·  Работает только после явного разрешения пользователя. Не вводит пароли и коды.", color = Muted, fontSize = 11.sp)
                        Text("CLICKORA  •  VERSION 1.0.0", color = Color(0xFF647180), fontSize = 10.sp, letterSpacing = 1.2.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
    }
}
