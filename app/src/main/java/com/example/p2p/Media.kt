package com.example.p2p

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlinx.coroutines.*

private val Purple: Color get() = themed(0xFF8B5CF6)
private val Chip: Color get() = themed(0xFF1A1638)

private fun fetch(context: Context, url: String, name: String): java.io.File {
    val dir = java.io.File(context.cacheDir, "open/" + url.hashCode()).apply { mkdirs() }
    val target = java.io.File(dir, java.io.File(name).name.ifBlank { "file" })
    if (!target.exists()) {
        val part = java.io.File(target.path + ".part")
        java.net.URL(url).openStream().use { i -> part.outputStream().use { i.copyTo(it) } }
        part.renameTo(target)
    }
    return target
}

private fun mimeOf(name: String) = android.webkit.MimeTypeMap.getSingleton()
    .getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"

/** Hands the file to another app: `share` sends it, otherwise it is opened. */
private fun send(context: Context, scope: CoroutineScope, url: String, name: String, share: Boolean) {
    scope.launch {
        try {
            val file = withContext(Dispatchers.IO) { fetch(context, url, name) }
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val intent = if (share) Intent(Intent.ACTION_SEND).setType(mimeOf(name)).putExtra(Intent.EXTRA_STREAM, uri)
                else Intent(Intent.ACTION_VIEW).setDataAndType(uri, mimeOf(name))
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(if (share) Intent.createChooser(intent, "اشتراک‌گذاری") else intent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "برنامه‌ای برای این فایل پیدا نشد یا دریافت ناموفق بود", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, click: () -> Unit) =
    Column(Modifier.clickable(onClick = click).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).background(Chip, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, label, tint = Color.White) }
        Text(label, color = Color.White, fontSize = 12.sp)
    }

@Composable
fun ViewerBar(url: String, name: String, modifier: Modifier, save: () -> Unit, small: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Row(modifier.fillMaxWidth().background(Color(0xCC07071A), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly) {
        Action(Icons.Default.Download, "ذخیره", save)
        small?.let { Action(Icons.Default.Compress, "کم‌حجم", it) }
        Action(Icons.Default.Share, "اشتراک") { send(context, scope, url, name, true) }
        Action(Icons.Default.OpenInNew, "باز کردن با") { send(context, scope, url, name, false) }
    }
}

/** Voice message URLs of the open chat, oldest first, and the one to start next. */
var voiceOrder: List<String> = emptyList()
private var voiceNext by mutableStateOf("")

@Composable
fun VoicePlayer(url: String) {
    var player by remember { mutableStateOf<android.media.MediaPlayer?>(null) }
    var playing by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var seconds by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    DisposableEffect(url) { onDispose { player?.release(); player = null } }
    LaunchedEffect(playing) {
        while (playing) {
            player?.let { progress = it.currentPosition.toFloat() / it.duration.coerceAtLeast(1); seconds = it.currentPosition / 1000 }
            delay(100)
        }
    }
    fun start(p: android.media.MediaPlayer) { p.playbackParams = p.playbackParams.setSpeed(speed); p.start(); playing = true }
    fun toggle() {
        val p = player
        if (loading) return
        if (p != null) { if (playing) { p.pause(); playing = false } else start(p); return }
        runCatching {
            val n = android.media.MediaPlayer()
            n.setDataSource(url)
            n.setOnPreparedListener { loading = false; start(it) }
            n.setOnCompletionListener { playing = false; progress = 0f; voiceNext = voiceOrder.getOrNull(voiceOrder.indexOf(url) + 1).takeIf { url in voiceOrder } ?: "" }
            n.setOnErrorListener { mp, _, _ -> mp.release(); player = null; loading = false; playing = false; true }
            player = n; loading = true
            n.prepareAsync()
        }.onFailure { loading = false }
    }
    LaunchedEffect(voiceNext) { if (voiceNext == url) { voiceNext = ""; if (!playing) toggle() } }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.width(240.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(Purple, CircleShape).clickable { toggle() }, contentAlignment = Alignment.Center) {
                if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "پخش", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Canvas(Modifier.fillMaxWidth().height(28.dp).pointerInput(Unit) {
                    detectTapGestures { tap -> player?.takeIf { !loading }?.let {
                        progress = (tap.x / size.width).coerceIn(0f, 1f); it.seekTo((progress * it.duration).toInt()) } }
                }) {
                    val step = size.width / 30
                    for (i in 0 until 30) {
                        val h = size.height * (0.25f + ((url.hashCode() ushr (i % 24)) and 7) / 10f)
                        drawRoundRect(if (i < progress * 30) Color.White else Color(0x66FFFFFF), androidx.compose.ui.geometry.Offset(i * step, (size.height - h) / 2),
                            androidx.compose.ui.geometry.Size(step * .55f, h), androidx.compose.ui.geometry.CornerRadius(step))
                    }
                }
                Text("${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}", color = themed(0xFFC4B5FD), fontSize = 11.sp)
            }
            TextButton(onClick = {
                speed = if (speed == 1f) 1.5f else if (speed == 1.5f) 2f else 1f
                if (playing) player?.let { start(it) }
            }, contentPadding = PaddingValues(0.dp), modifier = Modifier.width(40.dp)) { Text("${speed}x".replace(".0", ""), color = Color.White, fontSize = 12.sp) }
        }
    }
}

@Composable
fun FileCard(url: String, name: String, save: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val type = name.substringAfterLast('.', "").uppercase().take(4)
    Row(Modifier.width(240.dp).background(Chip, RoundedCornerShape(16.dp)).clickable { open = true }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).background(Purple, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Text(type.ifBlank { "FILE" }, color = Color.White, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) { Text(name, color = Color.White, fontSize = 14.sp, maxLines = 2); Text("برای دیدن بزنید", color = themed(0xFFC4B5FD), fontSize = 11.sp) }
        DownloadButton(save)
    }
    if (open) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        val context = LocalContext.current
        var pages by remember { mutableStateOf<List<android.graphics.Bitmap>>(emptyList()) }
        var text by remember { mutableStateOf("در حال دریافت…") }
        LaunchedEffect(url) {
            try {
                withContext(Dispatchers.IO) {
                    val file = fetch(context, url, name)
                    if (type == "PDF") android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        android.graphics.pdf.PdfRenderer(fd).use { pdf ->
                            pages = (0 until minOf(pdf.pageCount, 20)).map { n -> pdf.openPage(n).use { page ->
                                val bitmap = android.graphics.Bitmap.createBitmap(1000, 1000 * page.height / page.width, android.graphics.Bitmap.Config.ARGB_8888)
                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bitmap
                            } }
                        }
                        text = ""
                    } else text = if (type in listOf("TXT", "MD", "CSV", "JSON", "LOG", "XML", "KT", "PY", "JS")) file.readText().take(50000)
                        else "پیش‌نمایش این نوع فایل داخل برنامه نیست. «باز کردن با» را بزنید."
                }
            } catch (e: Exception) { text = "فایل دریافت یا خوانده نشد" }
        }
        Column(Modifier.fillMaxSize().background(themed(0xFF07071A))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ open = false }) { Icon(Icons.Default.Close, "بستن", tint = Color.White) }
                Text(name, color = Color.White, maxLines = 1)
            }
            LazyColumn(Modifier.weight(1f).padding(12.dp)) {
                if (text.isNotBlank()) item { Text(text, color = Color.White, fontSize = 14.sp) }
                items(pages.size) { Image(pages[it].asImageBitmap(), null, Modifier.fillMaxWidth().padding(bottom = 8.dp), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth) }
            }
            ViewerBar(url, name, Modifier, save)
        }
    }
}
