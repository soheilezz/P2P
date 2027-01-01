@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.p2p

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject

private var muteChanges by mutableIntStateOf(0)

@Composable
fun isMuted(key: String): Boolean {
    muteChanges
    return LocalContext.current.getSharedPreferences("mute", 0).getLong(key, 0L) > System.currentTimeMillis()
}

private fun setMute(context: android.content.Context, key: String, hours: Long?) {
    val until = if (hours == null) Long.MAX_VALUE else if (hours == 0L) 0L else System.currentTimeMillis() + hours * 3_600_000
    context.getSharedPreferences("mute", 0).edit().putLong(key, until).apply()
    muteChanges++
}

/** Mute durations, or unmute, plus any extra actions of the row. */
@Composable
fun RowMenu(key: String, close: () -> Unit, extra: List<Pair<String, () -> Unit>> = emptyList()) {
    val context = LocalContext.current
    val muted = isMuted(key)
    var choosing by remember { mutableStateOf(false) }
    @Composable
    fun item(label: String, click: () -> Unit) = Text(label, Modifier.fillMaxWidth().clickable(onClick = click).padding(horizontal = 24.dp, vertical = 14.dp), color = Color.White)
    ModalBottomSheet(close, containerColor = themed(0xFF12102B)) {
        Column(Modifier.padding(bottom = 24.dp)) {
            if (choosing) listOf<Pair<String, Long?>>("برای ۲ ساعت" to 2L, "برای ۸ ساعت" to 8L, "برای ۱ هفته" to 168L, "برای همیشه" to null)
                .forEach { (label, hours) -> item(label) { setMute(context, key, hours); close() } }
            else {
                item(if (muted) "🔔 باصدا کردن" else "🔕 بی‌صدا کردن") { if (muted) { setMute(context, key, 0L); close() } else choosing = true }
                extra.forEach { (label, action) -> item(label) { close(); action() } }
            }
        }
    }
}

@Composable
fun MuteBar(key: String) {
    var menu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val muted = isMuted(key)
    Button(onClick = { if (muted) setMute(context, key, 0L) else menu = true }, shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(containerColor = themed(0xFF1A1638), contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().padding(12.dp).height(52.dp)) { Text(if (muted) "🔔 Unmute" else "🔕 Mute") }
    if (menu) RowMenu(key, { menu = false })
}

/** Screenshot protection of one conversation; `query` is "with=handle" or "kind=group&id=5". */
@Composable
fun ProtectToggle(query: String, guard: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember(query) { mutableStateOf(false) }
    var allowed by remember(query) { mutableStateOf(false) }
    fun fail(e: Exception) = android.widget.Toast.makeText(context, e.message ?: "انجام نشد", android.widget.Toast.LENGTH_SHORT).show()
    LaunchedEffect(query) {
        while (true) {
            runCatching { withContext(Dispatchers.IO) { apiRequest("/api/protect?$query", token = sessionToken) } }
                .onSuccess { on = it.optBoolean("on"); allowed = it.optBoolean("can") }
            delay(5000)
        }
    }
    if (guard) {
        DisposableEffect(on) {
            chatProtected = on
            if (on) secureScreen(context, true)
            onDispose { chatProtected = false; if (on) secureScreen(context, context.getSharedPreferences("ui", 0).getBoolean("secure", false)) }
        }
    }
    if (allowed) IconButton(onClick = {
        scope.launch {
            try {
                val body = JSONObject().put("on", !on)
                query.split("&").forEach { body.put(it.substringBefore("="), it.substringAfter("=")) }
                val reply = withContext(Dispatchers.IO) { apiRequest("/api/protect", "POST", sessionToken, body) }
                if (!reply.optBoolean("ok", true)) error(reply.optString("error"))
                on = !on
                android.widget.Toast.makeText(context, if (on) "اسکرین‌شات ممنوع شد" else "اسکرین‌شات آزاد شد", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { fail(e) }
        }
    }) { Icon(if (on) Icons.Default.Lock else Icons.Default.LockOpen, "جلوگیری از اسکرین‌شات", tint = themed(0xFFA78BFA)) }
}
