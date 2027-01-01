package com.example.p2p

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private fun ui(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE)

/** The last server reply of each conversation, so a chat opens at once and reads offline. */
object ChatCache {
    private fun file(c: Context, token: String, chat: String) =
        java.io.File(c.cacheDir, "chat-" + (token + "|" + chat).hashCode() + ".json")

    fun on(c: Context) = ui(c).getBoolean("cache", true)
    fun read(c: Context, token: String, chat: String): String? =
        if (!on(c)) null else runCatching { file(c, token, chat).readText() }.getOrNull()

    fun write(c: Context, token: String, chat: String, json: String) {
        if (on(c)) runCatching { file(c, token, chat).writeText(json) }
        else runCatching { file(c, token, chat).delete() }
    }
}

/** Unsent text is kept for each conversation. */
object Drafts {
    fun read(c: Context, chat: String) = c.getSharedPreferences("drafts", Context.MODE_PRIVATE).getString(chat, "") ?: ""
    fun write(c: Context, chat: String, text: String) =
        c.getSharedPreferences("drafts", Context.MODE_PRIVATE).edit().putString(chat, text).apply()
}

/** A message on its way; `failed` turns it into a retry button. */
data class Outgoing(val key: Long, val text: String, val replyTo: Long, val failed: Boolean = false)

/** Plain text in which ||hidden parts|| stay covered until tapped. */
@Composable
fun SpoilerText(body: String) {
    var shown by remember(body) { mutableStateOf(false) }
    val pattern = remember { Regex("""\|\|(.+?)\|\|""", RegexOption.DOT_MATCHES_ALL) }
    val hidden = pattern.containsMatchIn(body)
    val text = pattern.replace(body) { if (shown) it.groupValues[1] else "▒".repeat(it.groupValues[1].length.coerceAtMost(40)) }
    Text(styled(text), color = themed(0xFFF1EEFF), fontSize = 15.sp, modifier = if (hidden) Modifier.clickable { shown = !shown } else Modifier)
}

@Composable
fun AppLockSwitch() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(ui(context).getBoolean("lock", false)) }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("قفل برنامه با اثر انگشت یا رمز گوشی", Modifier.weight(1f))
        Switch(on, {
            val secure = (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure
            if (it && !secure) android.widget.Toast.makeText(context, "اول برای گوشی قفل صفحه بگذارید", android.widget.Toast.LENGTH_LONG).show()
            else {
                on = it
                ui(context).edit().putBoolean("lock", it).apply()
            }
        })
    }
}

/** Covers the app until the phone's own lock is confirmed. Locks again after a minute away. */
@Composable
fun AppLock() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity ?: return
    var locked by remember { mutableStateOf(ui(context).getBoolean("lock", false)) }
    var leftAt by remember { mutableLongStateOf(0L) }
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) locked = false
    }
    fun ask() {
        val guard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        @Suppress("DEPRECATION")
        val intent = guard.createConfirmDeviceCredentialIntent("P2P", "برای باز کردن برنامه")
        if (intent == null) locked = false else confirm.launch(intent)
    }
    DisposableEffect(activity) {
        val watcher = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) leftAt = System.currentTimeMillis()
            // Picking a photo also leaves the app, so short absences do not lock it.
            if (event == Lifecycle.Event.ON_START && leftAt > 0 && System.currentTimeMillis() - leftAt > 60_000 &&
                ui(context).getBoolean("lock", false)) locked = true
        }
        activity.lifecycle.addObserver(watcher)
        onDispose { activity.lifecycle.removeObserver(watcher) }
    }
    if (locked) {
        LaunchedEffect(Unit) { ask() }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(themed(0xFF07071A)), contentAlignment = Alignment.Center) {
                Button(onClick = { ask() }) { Text("🔒 باز کردن قفل") }
            }
        }
    }
}

/** **bold**, __italic__ and `code`. */
private fun styled(text: String) = androidx.compose.ui.text.buildAnnotatedString {
    var last = 0
    Regex("""\*\*(.+?)\*\*|__(.+?)__|`(.+?)`""").findAll(text).forEach { m ->
        append(text.substring(last, m.range.first))
        val (bold, italic, code) = m.destructured
        val style = when {
            bold.isNotEmpty() -> androidx.compose.ui.text.SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            italic.isNotEmpty() -> androidx.compose.ui.text.SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            else -> androidx.compose.ui.text.SpanStyle(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, background = Color(0x33FFFFFF))
        }
        pushStyle(style); append(bold + italic + code); pop()
        last = m.range.last + 1
    }
    append(text.substring(last))
}
