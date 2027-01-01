@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.p2p

import androidx.compose.material.icons.filled.Edit

import androidx.compose.foundation.clickable

import androidx.compose.foundation.background

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.*
import org.json.JSONObject

var sessionToken = ""
var textScale by mutableFloatStateOf(1f)

fun secureScreen(context: android.content.Context, on: Boolean) {
    val window = (context as? android.app.Activity)?.window ?: return
    val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
    if (on) window.addFlags(flag) else window.clearFlags(flag)
}

private suspend fun call(path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
    val reply = apiRequest(path, if (body == null) "GET" else "POST", sessionToken, body)
    if (!reply.optBoolean("ok", true)) error(reply.optString("error"))
    reply
}

private fun toast(context: android.content.Context, text: String?) =
    android.widget.Toast.makeText(context, text ?: "انجام نشد", android.widget.Toast.LENGTH_SHORT).show()

@Composable
fun MoreSettings(logout: () -> Unit) {
    var removing by remember { mutableStateOf(false) }
    NotifySwitch()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hideReads by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { runCatching { hideReads = call("/api/privacy").optBoolean("hide_reads") } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("مخفی کردن تیک دیده‌شدن", Modifier.weight(1f))
        Switch(hideReads, { value -> scope.launch {
            try { if (call("/api/privacy", JSONObject().put("hide_reads", value)).optBoolean("ok")) hideReads = value }
            catch (e: Exception) { toast(context, e.message) }
        } })
    }
    val prefs = context.getSharedPreferences("ui", 0)
    var secure by remember { mutableStateOf(prefs.getBoolean("secure", false)) }
    var blocked by remember { mutableStateOf<List<String>?>(null) }
    var password by remember { mutableStateOf(false) }
    fun run(block: suspend () -> Unit) { scope.launch { try { block() } catch (e: Exception) { toast(context, e.message) } } }

    Text("اندازه متن", fontSize = 13.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("کوچک" to 0.9f, "عادی" to 1f, "بزرگ" to 1.2f).forEach { (label, value) ->
            FilterChip(textScale == value, { textScale = value; prefs.edit().putFloat("scale", value).apply() }, { Text(label) })
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("جلوگیری از اسکرین‌شات", Modifier.weight(1f))
        Switch(secure, { secure = it; prefs.edit().putBoolean("secure", it).apply(); secureScreen(context, it) })
    }
    TextButton(onClick = { run { val a = call("/api/blocked").getJSONArray("handles"); blocked = (0 until a.length()).map { a.getString(it) } } }) { Text("کاربران مسدود شده") }
    blocked?.let { list ->
        if (list.isEmpty()) Text("کسی مسدود نیست.", fontSize = 12.sp)
        list.forEach { handle -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text("\u2066@$handle\u2069", Modifier.weight(1f))
            TextButton(onClick = { run { call("/api/block", JSONObject().put("handle", handle).put("block", false)); blocked = list - handle } }) { Text("رفع مسدودیت") }
        } }
    }
    TextButton(onClick = { password = true }) { Text("تغییر رمز عبور") }
    TextButton(onClick = { run { call("/api/logout-others", JSONObject()); toast(context, "دستگاه‌های دیگر خارج شدند") } }) { Text("خروج از دستگاه‌های دیگر") }
    TextButton(onClick = { removing = true }) { Text("حذف حساب", color = themed(0xFFFF7B93)) }
    if (removing) {
        var confirm by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { removing = false }, title = { Text("حذف همیشگی حساب؟") },
            text = { Column {
                Text("نام، عکس و شناسه پاک می‌شوند و دیگر نمی‌توانید وارد شوید. پیام‌های فرستاده‌شده باقی می‌مانند.")
                OutlinedTextField(confirm, { confirm = it }, label = { Text("رمز عبور") }, visualTransformation = PasswordVisualTransformation())
            } },
            confirmButton = { Button(enabled = confirm.isNotEmpty(), onClick = { run {
                call("/api/delete-account", JSONObject().put("password", confirm)); removing = false; logout()
            } }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("انصراف") } })
    }
    if (password) {
        var old by remember { mutableStateOf("") }
        var new by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { password = false }, title = { Text("تغییر رمز") },
            text = { Column {
                OutlinedTextField(old, { old = it }, label = { Text("رمز فعلی") }, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(new, { new = it }, label = { Text("رمز جدید (حداقل ۱۰ نویسه)") }, visualTransformation = PasswordVisualTransformation())
            } },
            confirmButton = { Button(enabled = new.length >= 10, onClick = { run {
                call("/api/password", JSONObject().put("old", old).put("new", new)); password = false; toast(context, "رمز عوض شد")
            } }) { Text("ذخیره") } })
    }
}

@Composable
fun GroupSettings(id: Int, close: () -> Unit, photo: suspend (ByteArray, String) -> String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var info by remember { mutableStateOf<JSONObject?>(null) }
    var title by remember { mutableStateOf("") }
    var about by remember { mutableStateOf("") }
    fun run(block: suspend () -> Unit) { scope.launch { try { block() } catch (e: Exception) { toast(context, e.message) } } }
    suspend fun load() { val r = call("/api/groups/$id/info"); info = r; title = r.optString("title"); about = r.optString("description") }
    LaunchedEffect(id) { try { load() } catch (e: Exception) { toast(context, e.message); close() } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) run {
            val bytes = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)!!.use { it.readBytes() } }
            val small = withContext(Dispatchers.Default) {
                val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 512) }
                val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: error("این فایل عکس نیست")
                java.io.ByteArrayOutputStream().also { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
            }
            val media = photo(small, "image/jpeg")
            call("/api/groups/$id/update", JSONObject().put("photo", media)); load(); toast(context, "عکس گروه عوض شد")
        }
    }
    ModalBottomSheet(close, containerColor = themed(0xFF12102B)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            val data = info
            if (data == null) CircularProgressIndicator()
            else {
                val manage = data.optString("role") != "member"
                ProfileHeader(data.optString("avatar_url"), data.optString("title"), "${data.optInt("members")} عضو")
                if (manage) Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp).background(Accent, androidx.compose.foundation.shape.CircleShape).clickable { picker.launch("image/*") }, contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Edit, "تغییر عکس گروه", tint = androidx.compose.ui.graphics.Color.White)
                }
                if (manage) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("جلوگیری از اسکرین‌شات", Modifier.weight(1f)); ProtectToggle("kind=group&id=$id", false) }
                    OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("نام گروه") })
                    OutlinedTextField(about, { about = it }, Modifier.fillMaxWidth(), label = { Text("توضیحات") })
                    Button(onClick = { run { call("/api/groups/$id/update", JSONObject().put("title", title).put("description", about)); load(); toast(context, "ذخیره شد") } },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("ذخیره") }
                    val link = data.optString("link")
                    Text("لینک دعوت", fontSize = 13.sp)
                    TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(link)); toast(context, "لینک کپی شد") }) { Text("\u2066$link\u2069  ⧉") }
                    TextButton(onClick = { run { call("/api/groups/$id/update", JSONObject().put("reset_link", true)); load() } }) { Text("ساخت لینک جدید (قبلی باطل می‌شود)") }
                    GroupModeration(id, data.optJSONObject("rules"))
                } else AboutCard(data.optString("description"))
            }
        }
    }
}

@Composable
fun JoinGroup(onJoined: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf("") }
    OutlinedTextField(link, { link = it }, Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("لینک دعوت گروه") },
        trailingIcon = { if (link.isNotBlank()) TextButton(onClick = { scope.launch {
            try { call("/api/join-group", JSONObject().put("code", link.trim())); link = ""; onJoined(); toast(context, "عضو شدید") }
            catch (e: Exception) { toast(context, e.message) }
        } }) { Text("عضویت") } })
}

@Composable
fun PlayBadge() = Box(Modifier.size(64.dp).background(Color(0x668B5CF6), CircleShape), contentAlignment = Alignment.Center) {
    Box(Modifier.size(48.dp).background(themed(0xFF8B5CF6), CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.PlayArrow, "پخش", tint = Color.White, modifier = Modifier.size(32.dp))
    }
}

@Composable
fun VideoScreen(file: java.io.File) {
    val activity = LocalContext.current as? android.app.Activity
    var view by remember { mutableStateOf<android.widget.VideoView?>(null) }
    var playing by remember { mutableStateOf(true) }
    var at by remember { mutableIntStateOf(0) }
    var total by remember { mutableIntStateOf(0) }
    var wide by remember { mutableStateOf(false) }
    var ratio by remember { mutableFloatStateOf(16f / 9f) }
    DisposableEffect(Unit) { onDispose { activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED } }
    LaunchedEffect(view) { while (view != null) { at = view!!.currentPosition; total = view!!.duration.coerceAtLeast(0); playing = view!!.isPlaying; delay(250) } }
    fun seek(by: Int) { view?.let { it.seekTo((it.currentPosition + by).coerceIn(0, total)) } }
    fun toggle() { view?.let { if (it.isPlaying) it.pause() else it.start() } }
    fun clock(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize().pointerInput(total) {
            detectTapGestures(onTap = { toggle() }, onDoubleTap = { seek(if (it.x < size.width / 2) -10000 else 10000) })
        }) {
            AndroidView(factory = { c -> android.widget.VideoView(c).apply {
                setOnPreparedListener { if (it.videoHeight > 0) ratio = it.videoWidth.toFloat() / it.videoHeight }
                setVideoPath(file.absolutePath); start(); view = this } },
                modifier = Modifier.align(Alignment.Center).aspectRatio(ratio))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xAA000000)).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Slider(at.toFloat(), { at = it.toInt(); view?.seekTo(at) }, valueRange = 0f..total.coerceAtLeast(1).toFloat())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${clock(at)} / ${clock(total)}", color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    IconButton({ seek(-10000) }) { Icon(Icons.Default.Replay10, "۱۰ ثانیه عقب", tint = Color.White) }
                    IconButton({ toggle() }) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "پخش", tint = Color.White) }
                    IconButton({ seek(10000) }) { Icon(Icons.Default.Forward10, "۱۰ ثانیه جلو", tint = Color.White) }
                    IconButton({
                        wide = !wide
                        activity?.requestedOrientation = if (wide) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }) { Icon(if (wide) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, "تمام صفحه", tint = Color.White) }
                }
            }
        }
    }
}

@Composable
fun DownloadButton(save: () -> Unit) {
    var state by remember { mutableIntStateOf(0) }
    LaunchedEffect(state) { if (state == 1) { delay(1800); state = 2 } }
    IconButton({ if (state != 1) { state = 1; save() } }) {
        androidx.compose.animation.Crossfade(state, label = "download") {
            if (it == 1) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            else Icon(if (it == 2) Icons.Default.CheckCircle else Icons.Default.Download, "دانلود", tint = themed(0xFFA78BFA))
        }
    }
}
