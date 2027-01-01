@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.p2p

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*

fun pref(context: Context, key: String) = context.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean(key, true)

@Composable
private fun Toggle(key: String, label: String) {
    val context = LocalContext.current
    var on by remember { mutableStateOf(pref(context, key)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, { on = it; context.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean(key, it).apply() })
    }
}

@Composable
fun SettingsSheet(close: () -> Unit, logout: () -> Unit) = ModalBottomSheet(close, containerColor = themed(0xFF12102B)) {
    val context = LocalContext.current
    fun size() = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1024
    var cache by remember { mutableLongStateOf(size()) }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        Text("تنظیمات", fontSize = 22.sp, color = Color.White)
        Section("🎨 ظاهر") {
            Toggle("drop", "انیمیشن قطره‌ای نوار پایین")
            Toggle("haptic", "لرزش هنگام نگه داشتن")
            val colors = context.getSharedPreferences("ui", 0)
            var picked by remember { mutableIntStateOf(colors.getInt("accent", 0)) }
            TextButton(onClick = { picked = (picked + 1) % ACCENTS.size; Accent = ACCENTS[picked].second; colors.edit().putInt("accent", picked).apply() }) { Text("رنگ اصلی: " + ACCENTS[picked].first) }
            val ui = context.getSharedPreferences("ui", 0)
            var wall by remember { mutableIntStateOf(ui.getInt("wall", 0)) }
            TextButton(onClick = { wall = (wall + 1) % WALLS.size; ui.edit().putInt("wall", wall).apply() }) { Text("پس‌زمینه چت: " + WALLS[wall].first) }
            val look = context.getSharedPreferences("ui", 0)
            TextButton(onClick = { lightMode = !lightMode; look.edit().putBoolean("light", lightMode).apply() }) { Text(if (lightMode) "🌙 حالت تیره" else "☀️ حالت روشن") }
        }
        Section("↕ نوار پایین") { NavEditor() }
        Section("👤 حساب و ورود") {
            Accounts()
            Sessions(sessionToken)
            QrApprove(sessionToken)
            SecondPassword(sessionToken)
            BackupCodes(sessionToken)
        }
        Section("🔒 حریم خصوصی") {
            AppLockSwitch()
            PrivacySwitches(sessionToken)
            NoAddSwitch(sessionToken)
        }
        Section("💾 حافظه") {
            Toggle("cache", "ذخیره پیام‌ها روی گوشی")
            DownloadsCleaner()
            TextButton(onClick = { context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }; cache = size() }) {
                Text("پاک کردن حافظه موقت ($cache KB)")
            }
        }
        Section("🔔 اعلان و سایر") {
        MoreSettings(logout)
        }
        AdminPanel(sessionToken)
        TextButton(onClick = { confirm = true }) { Text("خروج از حساب", color = themed(0xFFFF7B93)) }
        Text("P2P نسخه " + (context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""), color = themed(0xFF9D97C4), fontSize = 12.sp)
    }
    if (confirm) LogoutDialog({ confirm = false }, logout)
}

@Composable
fun LogoutDialog(close: () -> Unit, logout: () -> Unit) = AlertDialog(onDismissRequest = close,
    title = { Text("خروج از حساب؟") },
    confirmButton = { Button(onClick = { close(); logout() }) { Text("خروج") } },
    dismissButton = { TextButton(onClick = close) { Text("انصراف") } })

val WALLS = listOf("پیش‌فرض" to Color.Transparent, "آبی" to Color(0xFF0B1D33), "سبز" to Color(0xFF0C241C), "زرشکی" to Color(0xFF2A0E1C))

val ACCENTS = listOf("بنفش" to Color(0xFF8B5CF6), "آبی" to Color(0xFF3B82F6), "سبز" to Color(0xFF10B981), "صورتی" to Color(0xFFEC4899), "نارنجی" to Color(0xFFF97316))

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth()) { Text(title, Modifier.weight(1f), fontSize = 16.sp); Text(if (open) "▲" else "▼") }
    if (open) Column { content() }
    HorizontalDivider()
}
