@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.p2p

import kotlinx.coroutines.ensureActive

import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Delete
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import android.graphics.BitmapFactory

internal const val SERVER_URL = "https://p2p-backend.qsd6rxkknrxgl7sq7wy02bfzc.workers.dev"
private val DarkBackground: Color get() = themed(0xFF07071A)
private val CardBackground: Color get() = themed(0xFF12102B)
internal var Accent by mutableStateOf(Color(0xFF8B5CF6))
private val TextWhite: Color get() = themed(0xFFF1EEFF)
private val GrayText: Color get() = themed(0xFF9D97C4)

private fun cleanHandle(value: String) = value.trim().lowercase().removePrefix("@").trim()
private fun shownHandle(value: String) = "\u2066@" + cleanHandle(value) + "\u2069"

@Composable
private fun RemoveDialog(token: String, title: String, actions: List<Pair<String, String>>, close: () -> Unit, done: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = { Text("این کار برگشت‌پذیر نیست.") },
        confirmButton = { Column { actions.forEach { (label, path) -> Button(onClick = {
            scope.launch {
                try {
                    val reply = withContext(Dispatchers.IO) { apiRequest(path, "POST", token, JSONObject()) }
                    if (!reply.optBoolean("ok", true)) error(reply.optString("error"))
                    done()
                } catch (e: Exception) { android.widget.Toast.makeText(context, e.message ?: "انجام نشد", android.widget.Toast.LENGTH_LONG).show() }
                close()
            }
        }) { Text(label) } } } },
        dismissButton = { TextButton(onClick = close) { Text("انصراف") } })
}

internal fun apiRequest(path: String, method: String = "GET", token: String? = null, body: JSONObject? = null): JSONObject {
    @Suppress("NAME_SHADOWING") val body = if (method == "POST") E2e.outgoing(path, body) else body
    val c = URL("$SERVER_URL$path").openConnection() as HttpURLConnection
    try {
        c.requestMethod = method
        c.connectTimeout = 20000
        c.readTimeout = 20000
        c.setRequestProperty("Content-Type", "application/json")
        if (!token.isNullOrBlank()) c.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            c.doOutput = true
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val status = c.responseCode
        val stream = if (status in 200..299) c.inputStream else c.errorStream
        val raw = stream?.bufferedReader()?.use { it.readText() } ?: ""
        val result = if (raw.isBlank()) JSONObject() else JSONObject(raw)
        if (status !in 200..299) throw Exception(result.optString("error", "خطای سرور: $status"))
        return result
    } finally { c.disconnect() }
}

@Composable
fun RemoteAvatar(url: String, label: String, size: Dp = 42.dp) {
    var bitmap by remember(url) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = if (url.startsWith("https://") || url.startsWith("http://")) {
            withContext(Dispatchers.IO) {
                try { URL(url).openStream().use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
                catch (_: Exception) { null }
            }
        } else null
    }
    if (bitmap != null) {
        Image(bitmap = bitmap!!, contentDescription = label, modifier = Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).background(themed(0xFF3B2A8C), CircleShape), contentAlignment = Alignment.Center) {
            Text(label.trim().take(1).ifBlank { "?" }, color = Color.White, fontSize = 16.sp)
        }
    }
}

data class Conversation(val handle: String, val name: String, val lastMessage: String, val isMine: Boolean,
    val unread: Int = 0, val online: Boolean = false, val avatar: String = "")
data class ChatMessage(val id: Long, val from: String, val body: String, val createdAt: String,
    val edited: Boolean = false, val deleted: Boolean = false, val replyBody: String = "", val forwardedFrom: String = "",
    val reactions: String = "[]")

private val Online: Color get() = themed(0xFF22D36B)

/** Server times are UTC; shown in the phone's own zone. */
private fun clockText(iso: String): String = runCatching {
    jalali(iso, "d MMMM، HH:mm")
}.getOrDefault("")

private fun jalali(iso: String, pattern: String): String =
    android.icu.text.SimpleDateFormat(pattern, android.icu.util.ULocale("fa_IR@calendar=persian"))
        .format(java.util.Date.from(java.time.Instant.parse(iso)))

private fun dayText(iso: String) = runCatching { jalali(iso, "EEEE d MMMM y") }.getOrDefault("")

/** A channel post to open, set by tapping a "forwarded from" line: channel id to post id. */
private var jumpTo by mutableStateOf<Pair<Int, Long>?>(null)
/** The person whose profile sheet is open. */
private var profileOf by mutableStateOf<String?>(null)

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openedLink = intent.dataString ?: ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openedLink = intent?.dataString ?: ""
        val prefs = getSharedPreferences("p2p_profile", MODE_PRIVATE)
        val ui = getSharedPreferences("ui", 0)
        Accent = ACCENTS[ui.getInt("accent", 0)].second
        lightMode = ui.getBoolean("light", false)
        E2e.app = applicationContext
        navContext = applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            ui.edit().putString("crash", e.stackTraceToString().take(4000)).commit()
            previous?.uncaughtException(t, e)
        }
        val crash = ui.getString("crash", null)
        val session = prefs.getString("token", "") ?: ""
        if (crash != null && session.isNotBlank()) Thread {
            runCatching { apiRequest("/api/crash", "POST", session, JSONObject().put("text", crash)); ui.edit().remove("crash").apply() }
        }.start()
        setContent {
            MaterialTheme(typography = vazir(), colorScheme = if (lightMode) lightColorScheme(primary = Accent) else darkColorScheme(
                primary = Accent, onPrimary = themed(0xFFFFFFFF),
                secondaryContainer = themed(0xFF2A1F5C), onSecondaryContainer = Accent,
                surfaceContainer = CardBackground, surfaceContainerHigh = CardBackground,
                background = DarkBackground, onBackground = TextWhite,
                surface = CardBackground, onSurface = TextWhite,
                surfaceVariant = themed(0xFF1D1940), onSurfaceVariant = TextWhite
            ), shapes = Shapes(
                extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp)
            )) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale * textScale)) {
                Box(Modifier.fillMaxSize().background(DarkBackground).safeDrawingPadding()) {
                VersionNotice()
                var token by remember { mutableStateOf(prefs.getString("token", "") ?: "") }
                    sessionToken = token
                    val app = androidx.compose.ui.platform.LocalContext.current
                    LaunchedEffect(token) {
                        app.getSharedPreferences("ui", 0).edit().putString("ntoken", token).apply()
                        registerDevice(token)
                        withContext(Dispatchers.IO) { runCatching { E2e.publish(token) } }
                        if (token.isNotBlank()) startNotify(app)
                    }
                    val host = androidx.compose.ui.platform.LocalContext.current
                    AppLock()
                    LaunchedEffect(Unit) {
                        val ui = host.getSharedPreferences("ui", 0)
                        textScale = ui.getFloat("scale", 1f); secureScreen(host, ui.getBoolean("secure", false))
                    }
                var name by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
                var handle by remember { mutableStateOf(prefs.getString("handle", "") ?: "") }
                var selectedChat by remember { mutableStateOf("") }
                if (token.isBlank()) {
                    AuthScreen { t, n, h ->
                        token = t; name = n; handle = h
                        prefs.edit().putString("token", t).putString("name", n).putString("handle", h).apply()
                    }
                } else if (selectedChat.isNotBlank() && jumpTo == null && androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 720) {
                    ChatScreen(token, handle, selectedChat) { selectedChat = "" }
                } else {
                    val wide = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 720
                    LinkedPost(token)
                    Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(0.42f)) {
                    HomeScreen(name, handle, token, onOpenChat = { selectedChat = cleanHandle(it) },
                        onProfileName = { name = it }, onLogout = {
                            prefs.edit().clear().apply(); token = ""; name = ""; handle = ""; selectedChat = ""
                        })
                    }
                    if (wide) Box(Modifier.weight(0.58f)) {
                        if (selectedChat.isNotBlank() && jumpTo == null) androidx.compose.runtime.key(selectedChat) { ChatScreen(token, handle, selectedChat) { selectedChat = "" } }
                        else Text("یک گفتگو را انتخاب کنید", Modifier.align(Alignment.Center), color = GrayText)
                    }
                    }
                }
                if (jumpTo != null) LaunchedEffect(jumpTo) { selectedChat = "" }
                profileOf?.let { person ->
                    PersonSheet(token, person, onClose = { profileOf = null }) { profileOf = null; selectedChat = cleanHandle(person) }
                }
                }
                }
            }
        }
    }
}

@Composable
fun AuthScreen(onAuthenticated: (String, String, String) -> Unit) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var registerMode by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(DarkBackground).verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Logo(220.dp)
        Spacer(Modifier.height(8.dp))
        Text(if (registerMode) "ساخت حساب کاربری" else "ورود به حساب کاربری", color = TextWhite, fontSize = 22.sp)
        Spacer(Modifier.height(25.dp))
        if (registerMode) {
            OutlinedTextField(name, { name = it }, label = { Text("نام شما") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(handle, { handle = it.filterNot { c -> c.isWhitespace() } }, label = { Text("شناسه کاربری (حروف بزرگ و کوچک فرقی ندارند)") },
            placeholder = { Text("مثلاً soheil123") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it }, label = { Text("رمز عبور") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (!registerMode) OutlinedTextField(second, { second = it }, label = { Text("رمز دوم (اگر فعال کرده‌ای)") },
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        if (registerMode) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(confirmPassword, { confirmPassword = it }, label = { Text("تکرار رمز عبور") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        Spacer(Modifier.height(20.dp))
        Button(enabled = !loading, onClick = {
            val clean = cleanHandle(handle)
            when {
                clean.isBlank() -> message = "شناسه را وارد کنید"
                !clean.matches(Regex("[a-z0-9_]{3,24}")) -> message = "شناسه نامعتبر است"
                password.isBlank() -> message = "رمز عبور را وارد کنید"
                registerMode && name.trim().length < 2 -> message = "نام باید حداقل ۲ حرف باشد"
                registerMode && password.length < 10 -> message = "رمز باید حداقل ۱۰ کاراکتر باشد"
                registerMode && password != confirmPassword -> message = "رمزها یکسان نیستند"
                else -> {
                    loading = true; message = "در حال اتصال به سرور..."
                    val requestName = name.trim(); val requestPassword = password; val isRegister = registerMode
                    Thread {
                        var resultToken = ""; var resultName = ""; var resultHandle = ""; var error = ""
                        try {
                            val body = JSONObject().put("handle", clean).put("password", requestPassword)
                            if (isRegister) body.put("name", requestName)
                            if (!isRegister) body.put("second", second)
                            val result = apiRequest(if (isRegister) "/api/register" else "/api/login", "POST", body = body)
                            resultToken = result.optString("token")
                            val user = result.optJSONObject("user") ?: JSONObject()
                            resultName = user.optString("name", user.optString("display_name", requestName))
                            resultHandle = cleanHandle(user.optString("handle", clean))
                            if (resultToken.isBlank()) error = "سرور توکن ورود را ارسال نکرد"
                            if (resultHandle.isBlank()) error = "شناسه کاربر دریافت نشد"
                        } catch (e: Exception) { error = e.message ?: "خطای نامشخص" }
                        mainHandler.post {
                            loading = false
                            if (error.isBlank()) onAuthenticated(resultToken, resultName, resultHandle) else message = error
                        }
                    }.start()
                }
            }
        }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (loading) CircularProgressIndicator(Modifier.size(22.dp), color = themed(0xFFFFFFFF))
            else Text(if (registerMode) "ثبت‌نام" else "ورود")
        }
        Spacer(Modifier.height(14.dp))
        Text(message, color = Accent)
        if (!registerMode) { ForgotPassword(); QrLogin(onAuthenticated) }
        TextButton(onClick = { registerMode = !registerMode; message = "" }) {
            Text(if (registerMode) "قبلاً حساب ساخته‌اید؟ ورود" else "حساب ندارید؟ ثبت‌نام کنید", color = Accent)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(name: String, handle: String, token: String, onOpenChat: (String) -> Unit,
               onProfileName: (String) -> Unit, onLogout: () -> Unit) {
    val handler = remember { Handler(Looper.getMainLooper()) }
    var tab by remember { mutableStateOf("چت‌ها") }
    var search by remember { mutableStateOf("") }
    var searchInfo by remember { mutableStateOf("") }
    var conversations by remember { mutableStateOf(listOf<Conversation>()) }
    var groups by remember { mutableStateOf(listOf<JSONObject>()) }
    var channels by remember { mutableStateOf(listOf<JSONObject>()) }
    var telegrams by remember { mutableStateOf(listOf<JSONObject>()) }
    var profileName by remember { mutableStateOf(name) }
    var myUserId by remember { mutableIntStateOf(0) }
    var activeCanPost by remember { mutableStateOf(false) }
    var bio by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    var visibility by remember { mutableStateOf("public") }
    var telegramInput by remember { mutableStateOf("") }
    var activeKind by remember { mutableStateOf("") }
    var activeId by remember { mutableIntStateOf(0) }
    var activeTitle by remember { mutableStateOf("") }
    var activePosts by remember { mutableStateOf(listOf<JSONObject>()) }
    var activeTelegramPosts by remember { mutableStateOf(listOf<JSONObject>()) }
    var activeTelegramName by remember { mutableStateOf("") }
    var detailInput by remember { mutableStateOf("") }
    var showMembers by remember { mutableStateOf(false) }

    fun refresh() {
        Thread {
            var conv = listOf<Conversation>(); var gs = listOf<JSONObject>(); var cs = listOf<JSONObject>(); var ts = listOf<JSONObject>()
            var prof = JSONObject(); var err = ""
            try {
                val cr = apiRequest("/api/conversations", token = token).optJSONArray("conversations") ?: JSONArray()
                conv = (0 until cr.length()).mapNotNull { i -> cr.optJSONObject(i)?.let {
                    Conversation(cleanHandle(it.optString("handle")), it.optString("name"), it.optString("last_message"), it.optBoolean("is_mine"),
                        it.optInt("unread"), it.optBoolean("online"), it.optString("avatar_url"))
                } }
                val ga = apiRequest("/api/groups", token = token).optJSONArray("groups") ?: JSONArray()
                gs = (0 until ga.length()).mapNotNull { ga.optJSONObject(it) }
                val ca = apiRequest("/api/channels", token = token).optJSONArray("channels") ?: JSONArray()
                cs = (0 until ca.length()).mapNotNull { ca.optJSONObject(it) }
                val ta = apiRequest("/api/telegram/channels", token = token).optJSONArray("channels") ?: JSONArray()
                ts = (0 until ta.length()).mapNotNull { ta.optJSONObject(it) }
                prof = apiRequest("/api/me", token = token).optJSONObject("user") ?: JSONObject()
            } catch (e: Exception) { err = e.message ?: "خطا در دریافت اطلاعات" }
            handler.post {
                conversations = conv; groups = gs; channels = cs; telegrams = ts
                if (prof.has("display_name")) profileName = prof.optString("display_name", name)
                myUserId = prof.optInt("id", 0)
                bio = prof.optString("bio", bio); avatarUrl = prof.optString("avatar_url", avatarUrl)
                error = err
            }
        }.start()
    }

    fun createItem(kind: String) {
        val t = titleInput.trim(); val d = descriptionInput.trim()
        if (t.length < 2) { error = "عنوان باید حداقل ۲ حرف باشد"; return }
        busy = true
        Thread {
            var err = ""
            try {
                val body = JSONObject().put("title", t).put("description", d)
                val route = if (kind == "group") "/api/groups" else "/api/channels"
                if (kind == "channel") body.put("visibility", visibility)
                apiRequest(route, "POST", token, body)
            } catch (e: Exception) { err = e.message ?: "خطا" }
            handler.post { busy = false; dialog = ""; titleInput = ""; descriptionInput = ""; error = err; refresh() }
        }.start()
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    var roomReply by remember { mutableStateOf("") }
    var target by remember { mutableLongStateOf(0L) }
    var stats by remember { mutableStateOf(JSONObject()) }

    fun openDetail(kind: String, item: JSONObject) {
        roomReply = ""
        target = 0L
        activeKind = kind; activeId = item.optInt("id"); activeTitle = item.optString("title")
        activeCanPost = kind == "group" || item.optInt("owner_id") == myUserId
        showMembers = false
        Thread {
            var list = listOf<JSONObject>(); var err = ""
            try {
                val route = if (kind == "group") "/api/groups/${item.optInt("id")}/messages" else "/api/channels/${item.optInt("id")}/posts"
                val key = if (kind == "group") "messages" else "posts"
                val a = apiRequest(route, token = token).optJSONArray(key) ?: JSONArray()
                list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            } catch (e: Exception) { err = e.message ?: "خطا" }
            handler.post { activePosts = list; error = err; dialog = "detail" }
        }.start()
    }

    // Unread numbers and last messages for groups and channels.
    LaunchedEffect(Unit) {
        while (true) {
            stats = withContext(Dispatchers.IO) { runCatching { apiRequest("/api/room-stats", token = token) }.getOrDefault(stats) }
            delay(6000)
        }
    }
    // Arriving from a "forwarded from" line.
    LaunchedEffect(jumpTo) {
        val (channel, post) = jumpTo ?: return@LaunchedEffect
        val info = withContext(Dispatchers.IO) { runCatching { apiRequest("/api/channels/$channel/info", token = token) }.getOrNull() }
        jumpTo = null
        if (info == null) android.widget.Toast.makeText(context, "این کانال در دسترس شما نیست", android.widget.Toast.LENGTH_SHORT).show()
        else {
            openDetail("channel", JSONObject().put("id", channel).put("title", info.optString("title")))
            target = post
        }
    }

    fun sendDetail() {
        val typed = detailInput.trim(); if (typed.isBlank()) return
        val text = if (roomReply.isBlank()) typed else "[[re:" + roomReply + "]]\n" + typed
        roomReply = ""
        val kind = activeKind; val id = activeId
        Thread {
            var err = ""
            try {
                val route = if (kind == "group") "/api/groups/$id/messages" else "/api/channels/$id/posts"
                apiRequest(route, "POST", token, JSONObject().put("body", text))
                val key = if (kind == "group") "messages" else "posts"
                val arr = apiRequest(route, token = token).optJSONArray(key) ?: JSONArray()
                val list = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                handler.post { activePosts = list; detailInput = ""; error = "" }
            } catch (e: Exception) { err = e.message ?: "خطا"; handler.post { error = err } }
        }.start()
    }

    fun saveProfile() {
        busy = true
        Thread {
            var err = ""
            try {
                apiRequest("/api/profile", "POST", token, JSONObject().put("name", profileName).put("bio", bio).put("avatar_url", avatarUrl))
            } catch (e: Exception) { err = e.message ?: "خطا" }
            handler.post { busy = false; error = if (err.isBlank()) "پروفایل ذخیره شد" else err; if (err.isBlank()) onProfileName(profileName) }
        }.start()
    }

    fun addTelegram() {
        val raw = telegramInput.trim()
        if (raw.isBlank()) { error = "آدرس کانال را وارد کنید"; return }
        busy = true
        Thread {
            var err = ""
            try { apiRequest("/api/telegram/channels", "POST", token, JSONObject().put("url", raw)) }
            catch (e: Exception) { err = e.message ?: "خطا" }
            handler.post { busy = false; dialog = ""; telegramInput = ""; error = err; refresh() }
        }.start()
    }

    fun readTelegram(item: JSONObject) {
        val user = item.optString("channel_username")
        Thread {
            var list = listOf<JSONObject>(); var err = ""
            try {
                val enc = URLEncoder.encode(user, "UTF-8")
                val a = apiRequest("/api/telegram/posts?username=$enc", token = token).optJSONArray("posts") ?: JSONArray()
                list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
            } catch (e: Exception) { err = e.message ?: "خطا" }
            handler.post { activeTelegramName = user; activeTelegramPosts = list; error = err; dialog = "telegram_detail" }
        }.start()
    }

    LaunchedEffect(token) { refresh(); while (true) { delay(20000); refresh() } }

    BackHandler(enabled = dialog.isNotBlank() || tab != "چت‌ها") {
        when {
            dialog.isNotBlank() -> { dialog = ""; showMembers = false }
            tab != "چت‌ها" -> tab = "چت‌ها"
        }
    }

    Column(Modifier.fillMaxSize().background(DarkBackground)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Logo()
                Text("پیام‌رسان شما", color = GrayText, fontSize = 11.sp)
            }
            var leaving by remember { mutableStateOf(false) }
            Text(shownHandle(handle), color = Accent, fontSize = 13.sp, maxLines = 1,
                modifier = Modifier.background(CardBackground, RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 8.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(40.dp).clip(CircleShape).background(themed(0xFF2A1022)).clickable { leaving = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ExitToApp, "خروج", tint = themed(0xFFFF7B93))
            }
            if (leaving) LogoutDialog({ leaving = false }, onLogout)
        }
        if (error.isNotBlank()) Text(error, color = if (error.contains("ذخیره") || error.contains("موفق")) Accent else themed(0xFFFF7777),
            modifier = Modifier.padding(horizontal = 16.dp), fontSize = 12.sp)

        fun openKey(key: String, title: String) {
            val kind = key.substringBefore(':'); val id = key.substringAfter(':')
            if (kind == "chat") onOpenChat(id) else openDetail(kind, JSONObject().put("id", id.toInt()).put("title", title)
                .put("owner_id", channels.firstOrNull { it.optInt("id") == id.toInt() }?.optInt("owner_id") ?: 0))
        }
        LaunchedEffect(openFavorite) {
            if (openFavorite.isNotEmpty()) {
                favorites().firstOrNull { it.first == openFavorite }?.let { openKey(it.first, it.second) }
                openFavorite = ""
            }
        }
        val tabFade = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(tab) { tabFade.snapTo(0f); tabFade.animateTo(1f, androidx.compose.animation.core.tween(220)) }
        Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer { alpha = tabFade.value; translationY = (1f - tabFade.value) * 40f }) {
            when (tab) {
                "همه", "علاقه‌مندی" -> {
                    val all = if (tab == "علاقه‌مندی") favorites() else
                        conversations.map { "chat:" + it.handle to shownHandle(it.handle) } +
                        groups.map { "group:" + it.optInt("id") to it.optString("title") } +
                        channels.map { "channel:" + it.optInt("id") to it.optString("title") }
                    LazyColumn(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (all.isEmpty()) item { Text("هنوز چیزی اینجا نیست. برای افزودن به علاقه‌مندی، روی چت، گروه یا کانال نگه دار.", color = GrayText) }
                        items(all) { (key, title) ->
                            Row(Modifier.fillMaxWidth().background(CardBackground, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                                .clickable { openKey(key, title) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(favoriteIcon(key), null, tint = Accent)
                                Text(title, Modifier.weight(1f).padding(horizontal = 12.dp), color = TextWhite)
                                Text(if (isFavorite(key)) "★" else "☆", Modifier.clickable { toggleFavorite(key, title) }.padding(6.dp), color = Accent)
                            }
                        }
                    }
                }
                "چت‌ها" -> Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
                    var found by remember { mutableStateOf(listOf<JSONObject>()) }
                    val clipboard = LocalClipboardManager.current
                    LaunchedEffect(search) {
                        if (cleanHandle(search).length < 2) { found = emptyList(); return@LaunchedEffect }
                        delay(400)
                        found = withContext(Dispatchers.IO) {
                            runCatching {
                                val a = apiRequest("/api/users/find?q=" + URLEncoder.encode(cleanHandle(search), "UTF-8"), token = token).getJSONArray("users")
                                (0 until a.length()).map { a.getJSONObject(it) }
                            }.getOrDefault(emptyList())
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(CircleShape)) { RemoteAvatar(avatarUrl, profileName, 48.dp) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(profileName, color = TextWhite, fontSize = 19.sp)
                            Text(shownHandle(handle) + "  ⧉", color = GrayText, fontSize = 13.sp,
                                modifier = Modifier.clickable { clipboard.setText(AnnotatedString("@" + cleanHandle(handle))) })
                        }
                        TextButton(onClick = { tab = "پروفایل" }) { Text("پروفایل", color = Accent) }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(search, { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                        shape = RoundedCornerShape(16.dp), placeholder = { Text("جستجوی کاربر با شناسه…") },
                        trailingIcon = { Icon(Icons.Default.Search, null, tint = Accent) })
                    found.forEach { u ->
                        Text(u.optString("name") + "  @" + u.optString("handle"), color = Accent,
                            modifier = Modifier.fillMaxWidth().clickable { search = ""; onOpenChat(u.optString("handle")) }.padding(10.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { onOpenChat(handle) }) { Text("🔖 پیام‌های ذخیره‌شده", color = Accent) }
                    if (conversations.isEmpty()) Text("هنوز گفتگویی ندارید.", color = GrayText)
                    var unread by remember { mutableStateOf("همه") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("همه", "خوانده‌نشده").forEach { FilterChip(unread == it, { unread = it }, { Text(it) }) } }
                    var held by remember { mutableStateOf("") }
                    var blocked by remember { mutableStateOf(listOf<String>()) }
                    var pins by remember { mutableStateOf(context.getSharedPreferences("p2p_pins", 0).getStringSet("chats", emptySet())!!.toSet()) }
                    val rowScope = rememberCoroutineScope()
                    fun change(path: String, body: JSONObject, done: () -> Unit) {
                        rowScope.launch {
                            try { withContext(Dispatchers.IO) { apiRequest(path, "POST", token, body) }; done() }
                            catch (e: Exception) { error = e.message ?: "خطا" }
                        }
                    }
                    LaunchedEffect(Unit) {
                        blocked = withContext(Dispatchers.IO) {
                            runCatching {
                                val a = apiRequest("/api/blocked", token = token).getJSONArray("handles")
                                (0 until a.length()).map { a.getString(it) }
                            }.getOrDefault(emptyList())
                        }
                    }
                    var archived by remember { mutableStateOf(context.getSharedPreferences("p2p_pins", 0).getStringSet("archived", emptySet())!!.toSet()) }
                    var showArchived by remember { mutableStateOf(false) }
                    val folderStore = context.getSharedPreferences("folders", 0)
                    var folderVersion by remember { mutableIntStateOf(0) }
                    var folder by remember { mutableStateOf("") }
                    val folderNames = listOf("خانواده", "دوستان", "کار")
                    fun folderOf(h: String): String { folderVersion; return folderStore.getString(h, "") ?: "" }
                    Row { (listOf("") + folderNames).forEach { name ->
                        TextButton(onClick = { folder = name }) { Text(name.ifEmpty { "همه پوشه‌ها" }, color = if (folder == name) Accent else GrayText, fontSize = 12.sp) }
                    } }
                    if (archived.isNotEmpty()) TextButton(onClick = { showArchived = !showArchived }) { Text(if (showArchived) "← همه گفتگوها" else "🗄 بایگانی (${archived.size})", color = Accent) }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(conversations.filter { (unread == "همه" || it.unread > 0) && (it.handle in archived) == showArchived && (folder.isEmpty() || folderOf(it.handle) == folder) }.sortedByDescending { it.handle in pins }, key = { it.handle }) { c ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(CardBackground).combinedClickable(onClick = { onOpenChat(c.handle) }, onLongClick = { held = c.handle }).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            var muting by remember { mutableStateOf(false) }
                            if (muting) RowMenu("chat:" + cleanHandle(c.handle), { muting = false })
                            DropdownMenu(expanded = held == c.handle, onDismissRequest = { held = "" }) {
                                folderNames.forEach { name ->
                                    DropdownMenuItem(text = { Text(if (folderOf(c.handle) == name) "برداشتن از $name" else "پوشه $name") }, onClick = {
                                        folderStore.edit().putString(c.handle, if (folderOf(c.handle) == name) "" else name).apply()
                                        folderVersion++; held = ""
                                    })
                                }
                                DropdownMenuItem(text = { Text(if (c.handle in archived) "خروج از بایگانی" else "بایگانی") }, onClick = {
                                    archived = if (c.handle in archived) archived - c.handle else archived + c.handle
                                    context.getSharedPreferences("p2p_pins", 0).edit().putStringSet("archived", archived).apply()
                                    if (archived.isEmpty()) showArchived = false
                                    held = ""
                                })
                                DropdownMenuItem(text = { Text(if (isFavorite("chat:" + c.handle)) "★ برداشتن از علاقه‌مندی" else "☆ افزودن به علاقه‌مندی") },
                                    onClick = { toggleFavorite("chat:" + c.handle, shownHandle(c.handle)); held = "" })
                                DropdownMenuItem(text = { Text("بی‌صدا / باصدا") }, onClick = { held = ""; muting = true })
                                DropdownMenuItem(text = { Text(if (c.handle in pins) "برداشتن سنجاق" else "سنجاق کردن") }, onClick = {
                                    pins = if (c.handle in pins) pins - c.handle else pins + c.handle
                                    context.getSharedPreferences("p2p_pins", 0).edit().putStringSet("chats", pins).apply()
                                    held = ""
                                })
                                val isBlocked = c.handle in blocked
                                DropdownMenuItem(text = { Text(if (isBlocked) "رفع مسدودیت" else "مسدود کردن") }, onClick = {
                                    held = ""
                                    change("/api/block", JSONObject().put("handle", c.handle).put("block", !isBlocked)) {
                                        blocked = if (isBlocked) blocked - c.handle else blocked + c.handle
                                    }
                                })
                                DropdownMenuItem(text = { Text("حذف گفتگو برای من") }, onClick = {
                                    held = ""; change("/api/chats/clear", JSONObject().put("with", c.handle).put("both", false)) { refresh() }
                                })
                                DropdownMenuItem(text = { Text("حذف برای هر دو") }, onClick = {
                                    held = ""; change("/api/chats/clear", JSONObject().put("with", c.handle).put("both", true)) { refresh() }
                                })
                            }
                            Box {
                                Box(Modifier.size(52.dp).clip(CircleShape)) { RemoteAvatar(c.avatar, c.name, 52.dp) }
                                if (c.online) Box(Modifier.align(Alignment.BottomEnd).size(13.dp).background(Online, CircleShape))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text((if (isMuted("chat:" + cleanHandle(c.handle))) "🔕 " else "") + (if (c.handle in pins) "📌 " else "") + c.name.ifBlank { shownHandle(c.handle) }, color = TextWhite, fontSize = 16.sp, maxLines = 1)
                                Text((if (c.isMine) "شما: " else "") + previewText(c.lastMessage), color = GrayText, maxLines = 1, fontSize = 13.sp)
                            }
                            if (c.unread > 0) Box(Modifier.background(Accent, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                Text(c.unread.toString(), color = themed(0xFFFFFFFF), fontSize = 12.sp)
                            }
                        }
                    } }
                }
                "گروه‌ها" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    SectionHeader("گروه‌ها") { dialog = "create_group"; titleInput = ""; descriptionInput = "" }
                    JoinGroup { refresh() }
                    var q by remember { mutableStateOf("") }
                    SearchFilter(q, { q = it })
                    LazyColumn { items(groups.filter { (it.optString("title") + it.optString("channel_username")).contains(q.trim(), true) }, key = { it.optInt("id") }) { g ->
                        var remove by remember { mutableStateOf(false) }
                        var menu by remember { mutableStateOf(false) }
                        RoomRow(g, "${g.optInt("member_count")} عضو", stats.optJSONObject("group")?.optJSONObject(g.optString("id")), { menu = true }) { openDetail("group", g) }
                        val owner = g.optString("role") == "owner"
                        if (menu) RowMenu("group:${g.optInt("id")}", { menu = false }, listOf((if (isFavorite("group:" + g.optInt("id"))) "★ برداشتن از علاقه‌مندی" else "☆ افزودن به علاقه‌مندی") to { toggleFavorite("group:" + g.optInt("id"), g.optString("title")) }, "ترک یا حذف" to { remove = true }, "گزارش" to { report(context, token, "group", g.optInt("id").toString()) }))
                        if (remove) RemoveDialog(token, g.optString("title"), listOf((if (owner) "حذف گروه" else "ترک گروه") to "/api/groups/${g.optInt("id")}/${if (owner) "delete" else "leave"}"),
                            { remove = false }) { groups = groups.filter { it.optInt("id") != g.optInt("id") } }
                    } }
                    if (groups.isEmpty()) Text("هنوز گروهی نساخته‌اید.", color = GrayText)
                }
                "کانال‌ها" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    SectionHeader("کانال‌ها") { dialog = "create_channel"; titleInput = ""; descriptionInput = "" }
                    JoinChannel(token) { openDetail("channel", it); refresh() }
                    var q by remember { mutableStateOf("") }
                    var filter by remember { mutableStateOf("همه") }
                    SearchFilter(q, { q = it }, listOf("همه", "عمومی", "خصوصی"), filter) { filter = it }
                    LazyColumn { items(channels.filter { (it.optString("title") + it.optString("channel_username")).contains(q.trim(), true) && (filter == "همه" || (it.optString("visibility") == "private") == (filter == "خصوصی")) }, key = { it.optInt("id") }) { c ->
                        var remove by remember { mutableStateOf(false) }
                        var menu by remember { mutableStateOf(false) }
                        RoomRow(c, "", stats.optJSONObject("channel")?.optJSONObject(c.optString("id")), { menu = true }) { openDetail("channel", c) }
                        if (menu) RowMenu("channel:${c.optInt("id")}", { menu = false }, listOf((if (isFavorite("channel:" + c.optInt("id"))) "★ برداشتن از علاقه‌مندی" else "☆ افزودن به علاقه‌مندی") to { toggleFavorite("channel:" + c.optInt("id"), c.optString("title")) }, "ترک یا حذف" to { remove = true }, "گزارش" to { report(context, token, "channel", c.optInt("id").toString()) }))
                        if (remove) RemoveDialog(token, c.optString("title"), listOf("ترک کانال" to "/api/channels/${c.optInt("id")}/leave", "حذف کانال (مالک)" to "/api/channels/${c.optInt("id")}/delete"),
                            { remove = false }) { channels = channels.filter { it.optInt("id") != c.optInt("id") } }
                    } }
                    if (channels.isEmpty()) Text("هنوز کانالی ندارید.", color = GrayText)
                }
                "تلگرام" -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                    SectionHeader("تلگرام") { dialog = "add_telegram"; telegramInput = "" }
                    Text("فقط کانال‌های عمومی قابل پیش‌نمایش هستند.", color = GrayText, fontSize = 12.sp)
                    var q by remember { mutableStateOf("") }
                    SearchFilter(q, { q = it })
                    LazyColumn { items(telegrams.filter { (it.optString("title") + it.optString("channel_username")).contains(q.trim(), true) }, key = { it.optInt("id") }) { t ->
                        var remove by remember { mutableStateOf(false) }
                        var menu by remember { mutableStateOf(false) }
                        ListRow(t.optString("title").ifBlank { shownHandle(t.optString("channel_username")) }, shownHandle(t.optString("channel_username")), t.optString("avatar_url"), { menu = true }) { readTelegram(t) }
                        if (menu) RowMenu("tg:${t.optString("channel_username")}", { menu = false }, listOf("ترک یا حذف" to { remove = true }))
                        if (remove) RemoveDialog(token, shownHandle(t.optString("channel_username")), listOf("حذف از فهرست" to "/api/telegram/channels/${t.optInt("id")}/delete"),
                            { remove = false }) { telegrams = telegrams.filter { it.optInt("id") != t.optInt("id") } }
                    } }
                    if (telegrams.isEmpty()) Text("هنوز کانال تلگرامی اضافه نکرده‌اید.", color = GrayText)
                }
                "پروفایل" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
                    var editing by remember { mutableStateOf(false) }
                    var settings by remember { mutableStateOf(false) }
                    if (settings) SettingsSheet({ settings = false }, onLogout)
                    val clipboard = LocalClipboardManager.current
                    ProfileHeader(avatarUrl, profileName, shownHandle(handle)) { AvatarPicker(token) { avatarUrl = it } }
                    ProfilePhotos(handle, true)
                    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        QuickAction(Icons.Default.Edit, "ویرایش") { editing = !editing }
                        QuickAction(Icons.Default.Bookmark, "ذخیره‌ها") { onOpenChat(handle) }
                        QuickAction(Icons.Default.ContentCopy, "کپی شناسه") { clipboard.setText(AnnotatedString("@" + cleanHandle(handle))) }
                        QuickAction(Icons.Default.Settings, "تنظیمات") { settings = true }
                    }
                    if (editing) {
                        OutlinedTextField(profileName, { profileName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام نمایشی") }, singleLine = true)
                        OutlinedTextField(bio, { bio = it }, modifier = Modifier.fillMaxWidth(), label = { Text("درباره من") }, minLines = 3)
                        Button(onClick = { saveProfile(); editing = false }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Text("ذخیره پروفایل") }
                    } else AboutCard(bio)
                }
            }
        }
        NotchBar(tab, onLogout) { tab = it; error = "" }
    }

    if (dialog == "create_group" || dialog == "create_channel") {
        val isGroup = dialog == "create_group"
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text(if (isGroup) "ساخت گروه" else "ساخت کانال") },
            text = { Column {
                OutlinedTextField(titleInput, { titleInput = it }, label = { Text("عنوان") }, singleLine = true)
                OutlinedTextField(descriptionInput, { descriptionInput = it }, label = { Text("توضیحات") })
                if (!isGroup) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("نوع:", color = TextWhite)
                    TextButton(onClick = { visibility = "public" }) { Text("عمومی", color = if (visibility == "public") Accent else GrayText) }
                    TextButton(onClick = { visibility = "private" }) { Text("خصوصی", color = if (visibility == "private") Accent else GrayText) }
                }
            } },
            confirmButton = { TextButton(onClick = { createItem(if (isGroup) "group" else "channel") }, enabled = !busy) { Text("ایجاد") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("انصراف") } })
    }

    if (dialog == "add_telegram") {
        AlertDialog(onDismissRequest = { dialog = "" }, title = { Text("افزودن کانال تلگرام") },
            text = { OutlinedTextField(telegramInput, { telegramInput = it }, label = { Text("لینک عمومی یا @username") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { addTelegram() }, enabled = !busy) { Text("افزودن") } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("انصراف") } })
    }

    if (dialog == "detail") {
        val isGroup = activeKind == "group"
        var channelInfo by remember(activeId, activeKind) { mutableStateOf(JSONObject()) }
        var infoOpen by remember(activeId, activeKind) { mutableStateOf(false) }
        var infoVersion by remember(activeId, activeKind) { mutableIntStateOf(0) }
        LaunchedEffect(activeId, activeKind, infoVersion) {
            if (!isGroup) channelInfo = withContext(Dispatchers.IO) {
                runCatching { apiRequest("/api/channels/$activeId/info", token = token) }.getOrDefault(JSONObject())
            }
        }
        val perms = channelInfo.optJSONArray("perms")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        val visitor = !isGroup && channelInfo.has("role") && channelInfo.optString("role").isBlank()
        Box(Modifier.size(0.dp)) { if (activeId > 0) ProtectToggle("kind=$activeKind&id=$activeId", true) }
        if (infoOpen && isGroup) GroupSettings(activeId, { infoOpen = false; refresh() }) { bytes, mime -> mediaPattern.find(upload(token, bytes, "group.jpg", mime))!!.groupValues[1] }
        if (infoOpen && !isGroup) ChannelInfo(token, activeId, channelInfo, perms, onClose = { infoOpen = false },
            onChanged = { infoVersion++ },
            onLeft = { infoOpen = false; dialog = ""; channels = channels.filter { it.optInt("id") != activeId } })
        Column(Modifier.fillMaxSize().background(DarkBackground)) {
            Row(Modifier.fillMaxWidth().background(CardBackground).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { dialog = ""; showMembers = false }) { Text("‹", color = Accent, fontSize = 28.sp) }
                Box(Modifier.clickable { infoOpen = true }) { RemoteAvatar(if (isGroup) groups.firstOrNull { it.optInt("id") == activeId }?.optString("avatar_url") ?: "" else channelInfo.optString("avatar_url"), activeTitle, 42.dp) }; Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).clickable { infoOpen = true }) {
                    Text(activeTitle, color = TextWhite, fontSize = 19.sp)
                    Text(if (isGroup) "گفتگوی گروهی" else "کانال", color = GrayText, fontSize = 12.sp)
                }
                TextButton(onClick = {
                    Thread {
                        try {
                            val route = if (isGroup) "/api/groups/$activeId/messages" else "/api/channels/$activeId/posts"
                            val key = if (isGroup) "messages" else "posts"
                            val a = apiRequest(route, token = token).optJSONArray(key) ?: JSONArray()
                            val list = (0 until a.length()).mapNotNull { a.optJSONObject(it) }
                            handler.post { activePosts = list }
                        } catch (e: Exception) { handler.post { error = e.message ?: "خطا" } }
                    }.start()
                }) { Text("↻", color = Accent, fontSize = 20.sp) }
                if (isGroup) TextButton(onClick = { showMembers = !showMembers }) {
                    Text(if (showMembers) "پیام‌ها" else "اعضا", color = Accent, fontSize = 12.sp)
                }
            }

            if (showMembers) {
                MemberManagementPanel(kind = activeKind, itemId = activeId, token = token, myHandle = handle)
            } else {
                if (error.isNotBlank()) Text(error, color = themed(0xFFFF7777), modifier = Modifier.padding(10.dp))
                PinBar("kind=$activeKind&id=$activeId")
                if (isGroup) Row { RulesBar(token, activeKind, activeId); RoomTools(token, activeKind, activeId) }
                var topic by remember(activeKind, activeId) { mutableStateOf("") }
                if (isGroup) TopicBar(activePosts.map { it.optString("body") }, topic) { topic = it; detailInput = if (it.isEmpty()) "" else "#$it " }
                LaunchedEffect(topic, detailInput.isEmpty()) { if (topic.isNotEmpty() && detailInput.isEmpty()) detailInput = "#$topic " }
                voiceOrder = voiceUrls(activePosts.map { it.optString("body") })
                RoomMessages(Modifier.weight(1f).fillMaxWidth(), activeKind, activeId, token, handle, if (topic.isEmpty()) activePosts else activePosts.filter { it.optString("body").startsWith("#$topic ") },
                    canManage = isGroup || "delete" in perms, canReply = isGroup || "post" in perms,
                    roomName = activeTitle, target = target,
                    allowForward = isGroup || !channelInfo.optBoolean("no_forward"),
                    onReply = { roomReply = it }, onRemoved = { gone -> activePosts = activePosts.filter { it.optLong("id") != gone } })
                if (roomReply.isNotBlank()) Row(Modifier.fillMaxWidth().background(CardBackground).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("پاسخ به: " + roomReply, color = Accent, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    TextButton(onClick = { roomReply = "" }) { Text("✕", color = GrayText) }
                }
                if (visitor) Button(onClick = {
                    val id = activeId
                    Thread {
                        val failed = runCatching { apiRequest("/api/channels/$id/join", "POST", token, JSONObject()) }.exceptionOrNull()
                        handler.post {
                            if (failed != null) error = failed.message ?: "خطا"
                            else { infoVersion++; refresh() }
                        }
                    }.start()
                }, modifier = Modifier.fillMaxWidth().padding(12.dp)) { Text("عضو شدن در کانال") }
                if (isGroup || "post" in perms) {
                    GroupGate(if (isGroup) activeId else 0) {
                    Column {
                    SideEffect { attachExtras = { close ->
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                            PollButton { detailInput = it; sendDetail(); close() }
                            StickerButton(token) { detailInput = it; sendDetail(); close() }
                        }
                    } }
                    if (!isGroup && detailInput.isNotBlank()) ScheduleButton(token, JSONObject().put("channel", activeId), detailInput) { detailInput = "" }
                    Row(Modifier.fillMaxWidth().background(CardBackground).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        AttachButtons(token, detailInput, { detailInput = it }, if (isGroup) "پیام گروه..." else "متن پست...", onText = { sendDetail() }) { marker -> detailInput = marker; sendDetail() }
                    }
                    }
                    }
                } else if (!isGroup) {
                    if (!visitor) MuteBar("channel:$activeId") else Text("", color = GrayText,
                        modifier = Modifier.fillMaxWidth().background(CardBackground).padding(14.dp))
                }
            }
        }
    }

    if (dialog == "telegram_detail") {
        Column(Modifier.fillMaxSize().background(DarkBackground)) {
            Row(Modifier.fillMaxWidth().background(CardBackground).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { dialog = "" }) { Text("‹", color = Accent, fontSize = 28.sp) }
                Text("@$activeTelegramName", color = TextWhite, fontSize = 18.sp, modifier = Modifier.weight(1f))
                var every by remember { mutableIntStateOf(0) }
                var timers by remember { mutableStateOf(false) }
                val reload = { readTelegram(JSONObject().put("channel_username", activeTelegramName)) }
                LaunchedEffect(every, activeTelegramName) { while (every > 0) { delay(every * 60_000L); reload() } }
                TextButton(onClick = { reload() }) { Text("↻", color = Accent, fontSize = 22.sp) }
                Box {
                    TextButton(onClick = { timers = true }) { Text("⚙", color = if (every > 0) Online else Accent, fontSize = 20.sp) }
                    DropdownMenu(expanded = timers, onDismissRequest = { timers = false }) {
                        listOf("خاموش" to 0, "هر ۱۰ دقیقه" to 10, "هر یک ساعت" to 60, "هر روز" to 1440).forEach { (label, minutes) ->
                            DropdownMenuItem(text = { Text((if (every == minutes) "✓ " else "") + label) }, onClick = { every = minutes; timers = false })
                        }
                    }
                }
            }
            var find by remember(activeTelegramName) { mutableStateOf("") }
            SearchFilter(find, { find = it })
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(14.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                item {
                    val more = rememberCoroutineScope()
                    TextButton(onClick = { more.launch { runCatching {
                        fun number(p: JSONObject) = p.optString("url").substringAfterLast('/').toLongOrNull() ?: 0L
                        val user = activeTelegramName
                        val oldest = activeTelegramPosts.map { number(it) }.filter { it > 0 }.minOrNull() ?: return@runCatching
                        val array = withContext(Dispatchers.IO) { apiRequest("/api/telegram/posts?username=" + URLEncoder.encode(user.removePrefix("@"), "UTF-8") + "&before=$oldest", token = token) }.getJSONArray("posts")
                        if (user != activeTelegramName) return@runCatching
                        val ascending = number(activeTelegramPosts.first()) < number(activeTelegramPosts.last())
                        val all = (activeTelegramPosts + (0 until array.length()).map { array.getJSONObject(it) }).distinctBy { it.optString("url") }
                        activeTelegramPosts = if (ascending) all.sortedBy { number(it) } else all.sortedByDescending { number(it) }
                    } } }) { Text("⬇ پست‌های قدیمی‌تر", color = Accent) }
                }
                items(activeTelegramPosts.filter { it.optString("text").contains(find, ignoreCase = true) }) { post ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(post.optString("date"), color = GrayText, fontSize = 11.sp)
                            Spacer(Modifier.height(6.dp))
                            val photo = post.optString("photo")
                            val video = post.optString("video")
                            val audio = post.optString("audio")
                            if (video.isNotBlank()) VideoButton(video, photo) else if (photo.isNotBlank()) RemoteImage(photo)
                            val document = post.optString("document")
                            if (document.isNotBlank()) {
                                val links = androidx.compose.ui.platform.LocalUriHandler.current
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(themed(0xFF1A1638))
                                    .clickable { runCatching { links.openUri(post.optString("url")) } }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(44.dp).background(Accent, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) { Text("⬇", color = Color.White) }
                                    Spacer(Modifier.width(10.dp))
                                    Column { Text(document, color = TextWhite, fontSize = 14.sp); Text(post.optString("document_size") + " • باز کردن در تلگرام", color = GrayText, fontSize = 11.sp) }
                                }
                            }
                            if (audio.isNotBlank()) VoicePlayer(audio)
                            val shown = post.optString("text").ifBlank { post.optString("url") }
                            val copier = LocalClipboardManager.current
                            androidx.compose.foundation.text.selection.SelectionContainer { Text(shown, color = TextWhite, fontSize = 15.sp) }
                            TextButton(onClick = { copier.setText(AnnotatedString(shown)) }) { Text("⧉ کپی متن", color = Accent, fontSize = 12.sp) }
                            var forwarding by remember { mutableStateOf(false) }
                            val sender = rememberCoroutineScope()
                            val host = androidx.compose.ui.platform.LocalContext.current
                            fun sendTo(to: String) { sender.launch {
                                val ok = runCatching { withContext(Dispatchers.IO) { apiRequest("/api/messages", "POST", token,
                                    JSONObject().put("to", to).put("body", (shown + "\n" + post.optString("url")).take(4000))) } }.isSuccess
                                android.widget.Toast.makeText(host, if (ok) "ارسال شد" else "ارسال نشد", android.widget.Toast.LENGTH_SHORT).show()
                            } }
                            Row {
                                TextButton(onClick = { sendTo(cleanHandle(handle)) }) { Text("🔖 ذخیره", color = Accent, fontSize = 12.sp) }
                                TextButton(onClick = { forwarding = true }) { Text("↪ فوروارد", color = Accent, fontSize = 12.sp) }
                                TelegramDownload(token, post.optString("url"))
                            }
                            if (forwarding) ForwardDialog(token, handle, onClose = { forwarding = false }) { forwarding = false; sendTo(it) }
                            if (post.optString("url").isNotBlank()) Text(post.optString("url"), color = Accent, fontSize = 12.sp)
                        }
                    }
                }
                if (activeTelegramPosts.isEmpty()) item {
                    Text("پستی دریافت نشد؛ ممکن است کانال خصوصی باشد یا تلگرام دسترسی را محدود کرده باشد.", color = GrayText)
                }
            }
            MuteBar("tg:$activeTelegramName")
        }
    }
}

data class GroupMember(val handle: String, val name: String, val role: String)

@Composable
fun MemberManagementPanel(kind: String, itemId: Int, token: String, myHandle: String) {
    val handler = remember { Handler(Looper.getMainLooper()) }
    var members by remember { mutableStateOf(listOf<GroupMember>()) }
    var newHandle by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val isGroup = kind == "group"
    val baseRoute = if (isGroup) "/api/groups/$itemId/members" else "/api/channels/$itemId/members"

    fun loadMembers() {
        loading = true
        Thread {
            var result = listOf<GroupMember>(); var error = ""
            try {
                val response = apiRequest(baseRoute, token = token)
                val array = response.optJSONArray("members") ?: JSONArray()
                result = (0 until array.length()).mapNotNull { i ->
                    val item = array.optJSONObject(i) ?: return@mapNotNull null
                    GroupMember(cleanHandle(item.optString("handle")),
                        item.optString("display_name", item.optString("name")),
                        item.optString("role", "member"))
                }
            } catch (e: Exception) { error = e.message ?: "خطا در دریافت اعضا" }
            handler.post { members = result; message = error; loading = false }
        }.start()
    }

    fun memberAction(action: String, memberHandle: String) {
        val clean = cleanHandle(memberHandle)
        if (clean.isBlank()) { message = "شناسه کاربر را وارد کنید"; return }
        loading = true
        Thread {
            var error = ""
            try {
                apiRequest(baseRoute, "POST", token,
                    JSONObject().put("action", action).put("handle", clean))
            } catch (e: Exception) { error = e.message ?: "عملیات انجام نشد" }
            handler.post {
                loading = false
                message = if (error.isBlank()) "عملیات با موفقیت انجام شد" else error
                if (error.isBlank()) loadMembers()
            }
        }.start()
    }

    LaunchedEffect(kind, itemId) { loadMembers() }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("اعضای ${if (isGroup) "گروه" else "کانال"}", color = TextWhite, fontSize = 19.sp,
                modifier = Modifier.weight(1f))
            TextButton(onClick = { loadMembers() }) { Text("تازه‌سازی", color = Accent) }
        }
        if (message.isNotBlank()) Text(message, color = if (message.contains("موفق")) Accent else themed(0xFFFF7777), fontSize = 12.sp)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
        OutlinedTextField(newHandle, { newHandle = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("شناسه کاربر برای افزودن") }, placeholder = { Text("مثلاً soheil123") })
        Button(onClick = { val target = newHandle; newHandle = ""; memberAction("add", target) },
            enabled = !loading && newHandle.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
            Text("افزودن عضو")
        }
        Spacer(Modifier.height(10.dp))
        if (members.isEmpty() && !loading) Text("عضوی برای نمایش وجود ندارد.", color = GrayText)
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(members, key = { it.handle }) { member ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = CardBackground)) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(member.name.ifBlank { shownHandle(member.handle) }, color = TextWhite)
                                Text(shownHandle(member.handle), color = Accent, fontSize = 12.sp)
                                Text(when (member.role) {
                                    "owner" -> "صاحب"
                                    "admin" -> "مدیر"
                                    else -> "عضو"
                                }, color = GrayText, fontSize = 11.sp)
                            }
                            if (member.handle != cleanHandle(myHandle)) {
                                TextButton(onClick = { memberAction("remove", member.handle) }, enabled = !loading) {
                                    Text("حذف", color = themed(0xFFFF7777))
                                }
                            }
                        }
                        if (isGroup && member.handle != cleanHandle(myHandle) && member.role != "owner") {
                            TextButton(onClick = {
                                memberAction(if (member.role == "admin") "demote" else "promote", member.handle)
                            }, enabled = !loading) {
                                Text(if (member.role == "admin") "تنزل به عضو" else "ارتقا به مدیر",
                                    color = Accent, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileDialog(token: String, handle: String, onClose: () -> Unit) {
    var user by remember { mutableStateOf(JSONObject()) }
    LaunchedEffect(handle) {
        user = withContext(Dispatchers.IO) {
            runCatching {
                apiRequest("/api/users/search?handle=" + URLEncoder.encode(cleanHandle(handle), "UTF-8"), token = token).getJSONObject("user")
            }.getOrDefault(JSONObject())
        }
    }
    ContactSheet(user.optString("avatar_url"), user.optString("name", handle), shownHandle(handle), user.optString("bio"), onClose)
}

@Composable
private fun ForwardDialog(token: String, myHandle: String, onClose: () -> Unit, onPick: (String) -> Unit) {
    var targets by remember { mutableStateOf(listOf(cleanHandle(myHandle) to "🔖 پیام‌های ذخیره‌شده")) }
    LaunchedEffect(Unit) {
        val more = withContext(Dispatchers.IO) {
            runCatching {
                val a = apiRequest("/api/conversations", token = token).getJSONArray("conversations")
                (0 until a.length()).map { cleanHandle(a.getJSONObject(it).optString("handle")) to a.getJSONObject(it).optString("name") }
            }.getOrDefault(emptyList())
        }
        targets = (targets + more).distinctBy { it.first }
    }
    AlertDialog(onDismissRequest = onClose, confirmButton = { TextButton(onClick = onClose) { Text("لغو") } },
        title = { Text("فوروارد به") },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(targets, key = { it.first }) { (to, name) ->
                    Text(name, modifier = Modifier.fillMaxWidth().clickable { onPick(to) }.padding(12.dp))
                }
            }
        })
}

/** Picks a picture from the phone, shrinks it and uploads it as the profile photo. */
@Composable
private fun AvatarPicker(token: String, onDone: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    LaunchedEffect(note) { if (note.isNotBlank()) android.widget.Toast.makeText(context, note, android.widget.Toast.LENGTH_SHORT).show() }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) scope.launch {
            note = "در حال ارسال…"
            try {
                val link = withContext(Dispatchers.IO) {
                    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
                    val options = android.graphics.BitmapFactory.Options()
                    options.inSampleSize = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / 640)
                    val full = context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }!!
                    val side = minOf(full.width, full.height)
                    val square = android.graphics.Bitmap.createBitmap(full, (full.width - side) / 2, (full.height - side) / 2, side, side)
                    val small = android.graphics.Bitmap.createScaledBitmap(square, 320, 320, true)
                    val out = java.io.ByteArrayOutputStream()
                    small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
                    val data = android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP)
                    apiRequest("/api/avatar", "POST", token, JSONObject().put("data", data)).getString("avatar_url")
                }
                onDone(link)
                note = "عکس ذخیره شد"
            } catch (e: Exception) { note = e.message ?: "ارسال عکس ناموفق بود" }
        }
    }
    Box(Modifier.size(28.dp).background(Accent, CircleShape).clickable { picker.launch("image/*") }, contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Edit, "تغییر عکس", tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(token: String, myHandle: String, otherHandle: String, onBack: () -> Unit) {
    BackHandler { onBack() }
    val scope = rememberCoroutineScope()
    var gallery by remember { mutableStateOf(false) }
    val host2 = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val list = rememberLazyListState()
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var peer by remember { mutableStateOf(JSONObject()) }
    var readId by remember { mutableLongStateOf(0L) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var replyTo by remember { mutableStateOf<ChatMessage?>(null) }
    var editing by remember { mutableStateOf<ChatMessage?>(null) }
    var menuFor by remember { mutableLongStateOf(0L) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showProfile by remember { mutableStateOf(false) }
    var chatMenu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf<Boolean?>(null) }
    var forwarding by remember { mutableStateOf<ChatMessage?>(null) }
    val saved = cleanHandle(otherHandle) == cleanHandle(myHandle)
    val host = androidx.compose.ui.platform.LocalContext.current
    val chatKey = cleanHandle(otherHandle)
    var picked by remember { mutableStateOf(setOf<Long>()) }
    var forwardMany by remember { mutableStateOf(false) }
    var outgoing by remember { mutableStateOf(listOf<Outgoing>()) }

    fun show(result: JSONObject) {
        val a = result.optJSONArray("messages") ?: JSONArray()
        messages = (0 until a.length()).map { i ->
            val m = a.getJSONObject(i)
            ChatMessage(m.optLong("id"), cleanHandle(m.optString("from")), E2e.incoming(otherHandle, m.optString("body")), m.optString("created_at"),
                m.optBoolean("edited"), m.optBoolean("deleted"), E2e.incoming(otherHandle, m.optString("reply_body")), m.optString("forwarded_from"), m.optJSONArray("reactions")?.toString() ?: "[]")
        }
        messages = messages.filterNot { it.deleted }
        peer = result.optJSONObject("peer") ?: JSONObject()
        readId = result.optLong("read_id")
    }

    var typing by remember { mutableStateOf(false) }
    suspend fun load() {
        try {
            val result = withContext(Dispatchers.IO) {
                apiRequest("/api/messages?with=" + URLEncoder.encode(cleanHandle(otherHandle), "UTF-8"), token = token)
                    .also { if (it.toString().contains("🔒1:")) runCatching { E2e.learn(otherHandle, token) } }
            }
            show(result)
            typing = result.optBoolean("typing")
            ChatCache.write(host, token, chatKey, result.toString())
            error = ""
        } catch (e: Exception) { error = e.message ?: "خطا در دریافت پیام‌ها" }
    }

    LaunchedEffect(otherHandle) {
        while (true) {
            val last = messages.lastOrNull()?.id ?: 0L
            val fresh = withContext(Dispatchers.IO) {
                runCatching { apiRequest("/api/wait?after=$last&with=" + URLEncoder.encode(cleanHandle(otherHandle), "UTF-8"), token = token).optBoolean("new") }
            }
            if (fresh.getOrNull() == true) load()
            kotlinx.coroutines.delay(if (fresh.isFailure) 10000L else 500L)
        }
    }
    fun call(path: String, body: JSONObject, done: () -> Unit = {}) {
        sending = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { apiRequest(path, "POST", token, if (path.startsWith("/api/messages/")) E2e.outgoing(path, body, cleanHandle(otherHandle)) else body) }
                done()
                load()
            } catch (e: Exception) { error = e.message ?: "خطا" }
            sending = false
        }
    }

    fun deliver(item: Outgoing) {
        outgoing = outgoing.filter { it.key != item.key } + item.copy(failed = false)
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val reply = apiRequest("/api/messages", "POST", token,
                        JSONObject().put("to", chatKey).put("body", item.text).put("reply_to", item.replyTo))
                    if (!reply.optBoolean("ok", true)) error(reply.optString("error"))
                }
                load()
                outgoing = outgoing.filter { it.key != item.key }
            } catch (e: Exception) {
                error = e.message ?: "ارسال نشد"
                outgoing = outgoing.map { if (it.key == item.key) it.copy(failed = true) else it }
            }
        }
    }

    LaunchedEffect(otherHandle) {
        input = Drafts.read(host, chatKey)
        ChatCache.read(host, token, chatKey)?.let { runCatching { show(JSONObject(it)) } }
        while (true) { load(); delay(4000) }
    }
    LaunchedEffect(messages.lastOrNull()?.id) { if (messages.isNotEmpty() && query.isBlank()) list.scrollToItem(messages.lastIndex) }

    val shown = if (query.isBlank()) messages else messages.filter { it.body.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(DarkBackground, themed(0xFF07071A))))) {
        Row(Modifier.fillMaxWidth().background(CardBackground).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "بازگشت", tint = Accent) }
            Box(Modifier.size(42.dp).clip(CircleShape).clickable { showProfile = true }) { RemoteAvatar(peer.optString("avatar_url"), peer.optString("name", otherHandle), 42.dp) }
            Spacer(Modifier.width(10.dp))
            if (!saved) ProtectToggle("with=" + cleanHandle(otherHandle), true)
            Column(Modifier.weight(1f).clickable { showProfile = true }) {
                Text(if (saved) "پیام‌های ذخیره‌شده" else peer.optString("name").ifBlank { shownHandle(otherHandle) }, color = TextWhite, fontSize = 17.sp)
                val online = peer.optBoolean("online")
                Text(if (online) "آنلاین" else peer.optString("last_seen").let { if (it.isBlank()) shownHandle(otherHandle) else "آخرین بازدید " + clockText(it) },
                    color = if (online) Online else GrayText, fontSize = 12.sp)
            }
            IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Default.Search, "جستجو", tint = Accent) }
            Box {
                IconButton(onClick = { chatMenu = true }) { Icon(Icons.Default.MoreVert, "بیشتر", tint = Accent) }
                DropdownMenu(expanded = chatMenu, onDismissRequest = { chatMenu = false }) {
                    E2eButton(token, cleanHandle(otherHandle))
                    TimerButton(token, cleanHandle(otherHandle))
                    TextButton(onClick = { gallery = true }) { Text("🗂 فایل‌ها و لینک‌ها", color = Accent, fontSize = 12.sp) }
                    TextButton(onClick = { openChatSound(host2, cleanHandle(otherHandle)) }) { Text("🔔 صدا و بی‌صدا", color = Accent, fontSize = 12.sp) }
                    DropdownMenuItem(text = { Text("پاک کردن گفتگو برای من") }, onClick = { chatMenu = false; confirmClear = false })
                    if (!saved) DropdownMenuItem(text = { Text("حذف گفتگو برای هر دو") }, onClick = { chatMenu = false; confirmClear = true })
                }
            }
        }
        if (searching) OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth().padding(8.dp), singleLine = true,
            placeholder = { Text("جستجو در پیام‌ها") })
        if (error.isNotBlank()) Text(error, color = themed(0xFFFF7777), modifier = Modifier.padding(8.dp))
        if (picked.isNotEmpty()) Row(Modifier.fillMaxWidth().background(CardBackground), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            fun removeAll(both: Boolean) {
                val ids = picked
                picked = emptySet()
                scope.launch {
                    ids.forEach { id ->
                        val mine = messages.any { it.id == id && it.from == cleanHandle(myHandle) }
                        runCatching {
                            withContext(Dispatchers.IO) {
                                if (both && mine) apiRequest("/api/messages/$id/delete", "POST", token, JSONObject())
                                else apiRequest("/api/rooms/private/0/messages/$id/delete", "POST", token, JSONObject().put("both", false))
                            }
                        }.onFailure { error = it.message ?: "حذف نشد" }
                    }
                    load()
                }
            }
            Text(picked.size.toString() + " پیام", color = TextWhite, fontSize = 13.sp)
            TextButton(onClick = { forwardMany = true }) { Text("فوروارد", color = Accent) }
            TextButton(onClick = { removeAll(false) }) { Text("حذف برای من", color = Accent) }
            if (picked.all { id -> messages.any { it.id == id && it.from == cleanHandle(myHandle) } })
                TextButton(onClick = { removeAll(true) }) { Text("برای همه", color = themed(0xFFFF7B93)) }
            TextButton(onClick = { picked = emptySet() }) { Text("✕", color = GrayText) }
        }
        PinBar("with=" + cleanHandle(otherHandle))
        DisposableEffect(otherHandle) { onDispose { sendOnce = false } }
        SideEffect { attachExtras = { close ->
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
                fun send(text: String) { call("/api/messages", JSONObject().put("to", cleanHandle(otherHandle)).put("body", text)); close() }
                StickerButton(token) { send(it) }
                Row { ShareButtons { send(it) } }
                OnceButton()
                if (input.isNotBlank() && editing == null) {
                    ScheduleButton(token, JSONObject().put("to", cleanHandle(otherHandle)), input) { input = "" }
                    if (!input.startsWith("🔕")) TextButton(onClick = { input = "🔕 $input"; close() }) { Text("🔕 ارسال بی‌صدا", color = Accent) }
                }
            }
        } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { report(host2, token, "user", cleanHandle(otherHandle)) }) { Text("⚠ گزارش کاربر", color = GrayText, fontSize = 12.sp) }
        }
        if (gallery) {
            val link = Regex("""https?://\S+""")
            val found = messages.filter { !it.deleted }.mapNotNull { m ->
                val media = mediaPattern.find(m.body)
                if (onceMarker.containsMatchIn(m.body)) null else if (media != null) media.destructured.let { (id, _, name) -> name to "$SERVER_URL/media/$id" }
                else link.find(m.body)?.let { it.value to it.value }
            }.reversed()
            AlertDialog(onDismissRequest = { gallery = false }, title = { Text("فایل‌ها و لینک‌ها") },
                text = { LazyColumn { items(found) { (name, url) -> TextButton(onClick = {
                    runCatching { host2.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
                }) { Text(name, maxLines = 1) } } } },
                confirmButton = { TextButton(onClick = { gallery = false }) { Text("بستن") } })
        }
        var lastTyping by remember { mutableLongStateOf(0L) }
        LaunchedEffect(input) {
            if (input.isNotBlank() && editing == null && System.currentTimeMillis() - lastTyping > 4000) {
                lastTyping = System.currentTimeMillis()
                runCatching { withContext(Dispatchers.IO) { apiRequest("/api/typing", "POST", token, JSONObject().put("to", cleanHandle(otherHandle))) } }
            }
        }
        if (typing) Text("در حال نوشتن…", Modifier.padding(horizontal = 16.dp), color = Accent, fontSize = 12.sp)
        voiceOrder = voiceUrls(shown.map { it.body })
        val dayStarts = shown.distinctBy { dayText(it.createdAt) }.map { it.id }.toSet()
        LazyColumn(Modifier.weight(1f).fillMaxWidth()
            .background(if (lightMode) Color.Transparent else WALLS[androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("ui", 0).getInt("wall", 0)].second)
            .padding(horizontal = 10.dp), state = list,
            contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.id }) { msg ->
                if (msg.id in dayStarts) Text(dayText(msg.createdAt), Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    color = GrayText, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        val reactor = rememberCoroutineScope()
                        val reactContext = androidx.compose.ui.platform.LocalContext.current
                        val addReaction: (String) -> Unit = { emoji -> reactor.launch { react(reactContext, "private", msg.id, emoji); load() }; menuFor = 0L }
                val mine = msg.from == cleanHandle(myHandle)
                // In a right-to-left layout Start is the right-hand side.
                SwipeToReply(onReply = { if (!msg.deleted) { replyTo = msg; editing = null } }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.Start else Arrangement.End) {
                    Box {
                        Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (msg.id in picked) themed(0xFF7C3AED) else if (mine) themed(0xFF4C2FA8) else CardBackground)
                            .combinedClickable(
                                onClick = { if (picked.isNotEmpty()) picked = if (msg.id in picked) picked - msg.id else picked + msg.id },
                                onLongClick = { if (picked.isEmpty()) menuFor = msg.id })
                            .padding(12.dp)) {
                            if (msg.id in picked) Text("✓ انتخاب شده", color = TextWhite, fontSize = 11.sp)
                            if (msg.forwardedFrom.isNotBlank()) Text("↪ فوروارد از " + msg.forwardedFrom, color = Accent, fontSize = 12.sp)
                            if (msg.replyBody.isNotBlank()) Text("↩ " + previewText(msg.replyBody), color = GrayText, fontSize = 12.sp, maxLines = 2)
                            if (msg.deleted) Text("پیام حذف شد", color = GrayText, fontSize = 15.sp) else MessageBody(msg.body)
                        ReactionRow(JSONArray(msg.reactions), addReaction)
                            val ticks = if (!mine) "" else if (msg.id <= readId) "  ✓✓" else "  ✓"
                            Text((if (msg.edited && !msg.deleted) "ویرایش شده • " else "") + clockText(msg.createdAt) + ticks,
                                color = GrayText, fontSize = 10.sp)
                        }
                        if (menuFor == msg.id) MessageSheet({ menuFor = 0L },
                            reply = if (msg.deleted) null else ({ replyTo = msg; editing = null; menuFor = 0L }),
                            copy = if (msg.deleted) null else ({ clipboard.setText(AnnotatedString(if (mediaPattern.containsMatchIn(msg.body)) msg.body.substringAfter('\n', "") else msg.body)); menuFor = 0L }),
                            forward = if (msg.deleted) null else ({ forwarding = msg; menuFor = 0L }),
                            edit = if (msg.deleted || !mine) null else ({ editing = msg; replyTo = null; input = if (mediaPattern.containsMatchIn(msg.body)) msg.body.substringAfter('\n', "") else msg.body; menuFor = 0L }),
                            save = {
                                if (!msg.deleted) SaveItems(msg.body) { menuFor = 0L }
                                if (!msg.deleted) TextButton(onClick = { picked = setOf(msg.id); menuFor = 0L }) { Text("☑ انتخاب چند پیام") }
                            },
                            deleteMine = { menuFor = 0L; call("/api/rooms/private/0/messages/${msg.id}/delete", JSONObject().put("both", false)) },
                            deleteAll = if (msg.deleted || !mine) null else ({ menuFor = 0L; call("/api/messages/${msg.id}/delete", JSONObject()) }),
                            react = if (msg.deleted) null else addReaction,
                            pinIt = if (msg.deleted) null else ({ pin(reactContext, reactor, "with=" + cleanHandle(otherHandle), msg.id); menuFor = 0L }))
                    }
                }
                }
            }
            items(outgoing, key = { "out" + it.key }) { item ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                    Column(Modifier.widthIn(max = 290.dp).clip(RoundedCornerShape(18.dp)).background(themed(0xFF3A2785))
                        .clickable(enabled = item.failed) { deliver(item) }.padding(12.dp)) {
                        Text(item.text, color = TextWhite, fontSize = 15.sp)
                        Text(if (item.failed) "✕ ارسال نشد — برای تلاش دوباره بزنید" else "🕓 در حال ارسال",
                            color = if (item.failed) themed(0xFFFF7777) else GrayText, fontSize = 10.sp)
                    }
                }
            }
        }
        val below by remember(list) { derivedStateOf {
            val info = list.layoutInfo
            info.totalItemsCount - 1 - (info.visibleItemsInfo.lastOrNull()?.index ?: 0)
        } }
        if (below > 0) FilledTonalButton(onClick = { scope.launch { list.animateScrollToItem(list.layoutInfo.totalItemsCount - 1) } },
            modifier = Modifier.align(Alignment.End).padding(horizontal = 12.dp)) { Text("↓ $below") }
        if (showProfile) ProfileDialog(token, otherHandle) { showProfile = false }
        confirmClear?.let { both ->
            AlertDialog(onDismissRequest = { confirmClear = null },
                title = { Text(if (both) "حذف برای هر دو؟" else "پاک کردن گفتگو؟") },
                text = { Text("این کار برگشت ندارد.") },
                confirmButton = { TextButton(onClick = {
                    confirmClear = null
                    call("/api/chats/clear", JSONObject().put("with", cleanHandle(otherHandle)).put("both", both)) { onBack() }
                }) { Text("بله") } },
                dismissButton = { TextButton(onClick = { confirmClear = null }) { Text("نه") } })
        }
        LaunchedEffect(outgoing.size) { if (outgoing.isNotEmpty()) list.scrollToItem(messages.size + outgoing.lastIndex) }
        if (forwardMany) ForwardDialog(token, myHandle, onClose = { forwardMany = false }) { to ->
            val ids = messages.filter { it.id in picked && !it.deleted }.map { it.id }
            forwardMany = false
            picked = emptySet()
            scope.launch {
                ids.forEach { id ->
                    runCatching { withContext(Dispatchers.IO) { apiRequest("/api/messages", "POST", token, JSONObject().put("to", to).put("forward_id", id)) } }
                        .onFailure { error = it.message ?: "فوروارد نشد" }
                }
                load()
            }
        }
        forwarding?.let { msg ->
            ForwardDialog(token, myHandle, onClose = { forwarding = null }) { to ->
                forwarding = null
                call("/api/messages", JSONObject().put("to", to).put("forward_id", msg.id))
            }
        }
        val context = editing ?: replyTo
        if (context != null) Row(Modifier.fillMaxWidth().background(CardBackground).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text((if (editing != null) "ویرایش: " else "پاسخ به: ") + previewText(context.body), color = Accent, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
            TextButton(onClick = { if (editing != null) input = ""; editing = null; replyTo = null }) { Text("✕", color = GrayText) }
        }
        if (peer.optBoolean("blocked")) Column(Modifier.fillMaxWidth().background(CardBackground).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val unblocker = rememberCoroutineScope()
            if (peer.optBoolean("blocked_by_me")) Button(onClick = { unblocker.launch {
                runCatching { withContext(Dispatchers.IO) { apiRequest("/api/block", "POST", token, JSONObject().put("handle", cleanHandle(otherHandle)).put("block", false)) } }
                    .onSuccess { peer = JSONObject(peer.toString()).put("blocked", false) }
            } }) { Text("رفع مسدودیت") }
            Text("امکان ارسال پیام در این گفتگو وجود ندارد", color = GrayText)
        }
        else Row(Modifier.fillMaxWidth().background(CardBackground).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AttachButtons(token, input, { input = it; if (editing == null) Drafts.write(host, chatKey, it) }, "پیام…", onText = {
                val text = input.trim()
                if (text.isNotBlank() && !sending) {
                    val edit = editing
                    if (edit != null) call("/api/messages/${edit.id}/edit", JSONObject().put("body", mediaPattern.find(edit.body)?.let { it.value + "\n" + text } ?: text)) { input = ""; editing = null }
                    else {
                        deliver(Outgoing(System.currentTimeMillis(), text, replyTo?.id ?: 0L))
                        input = ""
                        replyTo = null
                        Drafts.write(host, chatKey, "")
                    }
                }
            }) { marker -> call("/api/messages", JSONObject().put("to", cleanHandle(otherHandle)).put("body", marker).put("reply_to", replyTo?.id ?: 0)) { replyTo = null } }
        }
    }
}

// ---------- Attachments: a message body may start with [[media:id|kind|name]] ----------

private val mediaPattern = Regex("""^\[\[media:([a-f0-9-]{36})\|(image|video|audio|file)\|([^\]|]*)\]\]""")

private val forwardPattern = Regex("""^\[\[fwd:([^\]]*)\]\]\n?""")
private var quoteJump by mutableStateOf("")
private val replyPattern = Regex("""^\[\[re:([^\]]*)\]\]\n?""")

private fun previewText(raw: String): String {
    val body = raw.replaceFirst(replyPattern, "").replaceFirst(forwardPattern, "")
    val m = mediaPattern.find(body) ?: return body
    return when (m.groupValues[2]) { "image" -> "🖼 عکس"; "video" -> "🎬 ویدئو"; "audio" -> "🎤 صوت"; else -> "📎 " + m.groupValues[3] }
}

private var uploadProgress by mutableStateOf(0f)

internal suspend fun upload(token: String, bytes: ByteArray, name: String, mime: String): String {
    if (bytes.size > 20_000_000) error("حجم فایل باید کمتر از ۲۰ مگابایت باشد")
    val id = withContext(Dispatchers.IO) {
        val id = apiRequest("/api/upload", "POST", token, JSONObject().put("name", if (sendOnce && mime.startsWith("image/")) "once_$name" else name).put("mime", mime)).getString("id")
        // 600,000 bytes become 800,000 characters, so every piece decodes on its own.
        var from = 0
        var seq = 0
        uploadProgress = 0f
        while (from < bytes.size) {
            ensureActive()
            uploadProgress = from.toFloat() / bytes.size
            val to = minOf(from + 600_000, bytes.size)
            val data = android.util.Base64.encodeToString(bytes, from, to - from, android.util.Base64.NO_WRAP)
            apiRequest("/api/upload/$id", "POST", token, JSONObject().put("seq", seq).put("data", data))
            from = to
            seq++
        }
        id
    }
    val kind = when { mime.startsWith("image/") -> "image"; mime.startsWith("video/") -> "video"; mime.startsWith("audio/") -> "audio"; else -> "file" }
    val once = sendOnce && kind == "image"
    if (once) sendOnce = false
    return "[[media:" + id + "|" + kind + "|" + (if (once) "once_" else "") + name.replace("|", " ").replace("]", " ") + "]]"
}

/** Large photos are shrunk so that they upload quickly and fit the limit. */
private fun shrink(bytes: ByteArray): ByteArray {
    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val options = android.graphics.BitmapFactory.Options()
    options.inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 1600)
    val bitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return bytes
    val out = java.io.ByteArrayOutputStream()
    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
    return out.toByteArray()
}

@Composable
private fun RowScope.AttachButtons(token: String, value: String, onValue: (String) -> Unit, hint: String, onText: () -> Unit, onSend: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    // The hold gesture outlives recompositions, so it must call the newest callback.
    val latest by rememberUpdatedState(onSend)
    var recorder by remember { mutableStateOf<android.media.MediaRecorder?>(null) }
    val voice = remember { java.io.File(context.cacheDir, "voice.m4a") }
    fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_LONG).show()
    var uploading by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun send(load: suspend () -> Triple<ByteArray, String, String>) {
        val deliver = latest
        busy = true
        uploadProgress = 0f
        uploading = scope.launch {
            try { val (bytes, name, mime) = load(); deliver(upload(token, bytes, name, mime)) }
            catch (e: Exception) { toast(if (e is kotlinx.coroutines.CancellationException) "ارسال لغو شد" else e.message ?: "ارسال ناموفق بود") }
            busy = false
        }
    }
    var sheet by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Triple<ByteArray, String, String>?>(null) }
    var caption by remember { mutableStateOf("") }
    var seconds by remember { mutableIntStateOf(0) }
    var levels by remember { mutableStateOf(listOf<Float>()) }
    LaunchedEffect(recorder) {
        levels = emptyList(); seconds = 0
        var ticks = 0
        while (recorder != null) {
            val level = runCatching { recorder!!.maxAmplitude / 32767f }.getOrDefault(0f)
            levels = (levels + kotlin.math.sqrt(level)).takeLast(30)
            delay(100); seconds = ++ticks / 10
        }
    }
    var album by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    val photos = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents()) { album = it.take(10) }
    if (album.isNotEmpty()) {
        val latestSend by rememberUpdatedState(onSend)
        AlertDialog(onDismissRequest = { album = emptyList() }, title = { Text("ارسال ${album.size} عکس؟") },
            confirmButton = { Button(onClick = {
                val list = album; album = emptyList(); busy = true
                scope.launch {
                    for (uri in list) try {
                        val bytes = withContext(Dispatchers.IO) { shrink(context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }) }
                        latestSend(upload(token, bytes, "photo.jpg", "image/jpeg"))
                        delay(400)
                    } catch (e: Exception) { toast(e.message ?: "ارسال ناموفق بود") }
                    busy = false
                }
            }) { Text("ارسال") } },
            dismissButton = { TextButton(onClick = { album = emptyList() }) { Text("انصراف") } })
    }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) scope.launch {
            try { pending = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                var name = "file"
                resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) }
                var bytes = resolver.openInputStream(uri)!!.use { it.readBytes() }
                if (mime.startsWith("image/") && mime != "image/gif") Triple(shrink(bytes), name, "image/jpeg") else Triple(bytes, name, mime)
            } } catch (e: Exception) { toast(e.message ?: "فایل باز نشد") }
        }
    }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { if (it) toast("حالا دوباره روی میکروفون بزنید") }

    var startedAt by remember { mutableLongStateOf(0L) }
    var cancelling by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    fun startRecording() {
        runCatching {
            @Suppress("DEPRECATION")
            val r = android.media.MediaRecorder()
            r.setAudioSource(android.media.MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(64000)
            r.setOutputFile(voice.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            startedAt = System.currentTimeMillis()
        }.onFailure { toast("ضبط صدا شروع نشد") }
    }
    fun finishRecording(keep: Boolean) {
        val running = recorder ?: return
        recorder = null
        val ok = runCatching { running.stop() }.isSuccess
        running.release()
        val long = System.currentTimeMillis() - startedAt > 700
        if (keep && ok && long) preview = true
        else toast(if (!keep) "لغو شد" else "برای ضبط، دکمه را نگه دارید")
    }
    DisposableEffect(Unit) { onDispose { recorder?.release() } }
    if (preview) {
        val player = remember { android.media.MediaPlayer() }
        DisposableEffect(Unit) { onDispose { player.release() } }
        var playing by remember { mutableStateOf(false) }
        var progress by remember { mutableStateOf(0f) }
        var length by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) { runCatching { player.setDataSource(voice.absolutePath); player.prepare(); length = player.duration / 1000 }; player.setOnCompletionListener { playing = false; progress = 1f } }
        LaunchedEffect(playing) { while (playing) { progress = player.currentPosition / player.duration.coerceAtLeast(1).toFloat(); kotlinx.coroutines.delay(100) } }
        AlertDialog(onDismissRequest = { preview = false }, title = { Text("پیام صوتی") },
            text = { Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(Accent, CircleShape).clickable { runCatching { if (playing) player.pause() else player.start(); playing = !playing } },
                    contentAlignment = Alignment.Center) { Text(if (playing) "❚❚" else "▶", color = Color.White, fontSize = 18.sp) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp), color = Accent)
                    Text("%d:%02d".format(length / 60, length % 60), fontSize = 12.sp, color = GrayText)
                }
            } },
            confirmButton = { Button(onClick = { preview = false; send { Triple(voice.readBytes(), "voice.m4a", "audio/mp4") } }) { Text("ارسال ➤") } },
            dismissButton = { TextButton(onClick = { preview = false }) { Text("🗑 حذف", color = themed(0xFFFF7B93)) } })
    }

    OutlinedTextField(value, onValue, placeholder = { Text(hint) }, shape = RoundedCornerShape(26.dp), modifier = Modifier.weight(1f), maxLines = 4,
        trailingIcon = {
            if (busy) Box(Modifier.size(36.dp).clickable { uploading?.cancel() }, contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { uploadProgress }, modifier = Modifier.size(32.dp), color = Accent)
                Text("✕", fontSize = 12.sp)
            }
            else IconButton(onClick = { sheet = true }) { Icon(Icons.Default.AttachFile, "پیوست", tint = Accent) }
        })
    Spacer(Modifier.width(8.dp))
    if (value.isNotBlank() && recorder == null) FilledIconButton(onClick = onText, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Send, "ارسال") }
    else if (!busy) {
        if (recorder != null) RecordingBubble(levels, seconds, cancelling)
        if (locked) TextButton(onClick = { locked = false; finishRecording(false) }) { Text("لغو") }
        val grow by androidx.compose.animation.core.animateDpAsState(if (recorder != null) 62.dp else 46.dp, label = "mic")
        Box(contentAlignment = Alignment.Center, modifier = Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        permission.launch(android.Manifest.permission.RECORD_AUDIO)
                        return@awaitEachGesture
                    }
                    if (locked) { locked = false; finishRecording(true); return@awaitEachGesture }
                    startRecording()
                    var cancel = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (down.position.y - change.position.y > 80.dp.toPx() && recorder != null) { locked = true; cancelling = false; return@awaitEachGesture }
                        cancel = kotlin.math.abs(change.position.x - down.position.x) > 90.dp.toPx()
                        cancelling = cancel
                        change.consume()
                        if (!change.pressed) break
                    }
                    cancelling = false
                    finishRecording(!cancel)
                }
            }.size(grow).background(if (cancelling) themed(0xFFE5446D) else Accent, CircleShape)) {
            Icon(if (cancelling) Icons.Default.Delete else Icons.Default.Mic, "ضبط صدا", tint = Color.White)
        }
    }
    CameraButton { bytes, name, mime -> send { Triple(bytes, name, mime) } }
    if (sheet) AttachSheet({ sheet = false }) { sheet = false; if (it == "image/*") photos.launch(it) else picker.launch(it) }
    pending?.let { file ->
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet({ pending = null; caption = "" }) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 32.dp)) {
                Text(file.second, fontSize = 14.sp, maxLines = 1)
                val image = remember(file) { if (file.third.startsWith("image/")) android.graphics.BitmapFactory.decodeByteArray(file.first, 0, file.first.size) else null }
                if (image != null) Image(image.asImageBitmap(), null, Modifier.fillMaxWidth().heightIn(max = 300.dp))
                var editing by remember { mutableStateOf(false) }
                var working by remember { mutableStateOf(false) }
                val host = androidx.compose.ui.platform.LocalContext.current
                if (image != null && file.third != "image/gif") TextButton(onClick = { editing = true }) { Text("✏️ برش و نقاشی") }
                if (editing) ImageEditor(file.first, { editing = false }) { editing = false; pending = Triple(it, file.second, "image/jpeg") }
                if (file.third.startsWith("video/")) TextButton(enabled = !working, onClick = { working = true; scope.launch {
                    val small = runCatching { compressVideo(host, file.first) }.getOrNull()
                    working = false
                    if (small != null && small.size < file.first.size && pending === file) pending = Triple(small, "video.mp4", "video/mp4")
                    else toast("فشرده‌سازی کمکی نکرد")
                } }) { Text(if (working) "در حال فشرده‌سازی…" else "🗜 فشرده‌سازی (۷۲۰p)") }
                Text("${file.first.size / 1024} KB", color = GrayText, fontSize = 12.sp)
                OutlinedTextField(caption, { caption = it }, placeholder = { Text("توضیح اضافه کنید...") })
            Button(onClick = {
                val text = caption.trim(); val deliver = latest
                pending = null; caption = ""; busy = true
                scope.launch {
                    try { val marker = upload(token, file.first, file.second, file.third); deliver(if (text.isBlank()) marker else marker + "\n" + text) }
                    catch (e: Exception) { toast(e.message ?: "ارسال ناموفق بود") }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("ارسال") }
            }
        }
    }
}

@Composable
private fun Poster(url: String) {
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, url) {
        value = withContext(Dispatchers.IO) { runCatching { URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
    }
    image?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
}

@Composable
private fun RemoteImage(url: String) {
    var image by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var full by remember { mutableStateOf(false) }
    LaunchedEffect(url) {
        image = withContext(Dispatchers.IO) {
            runCatching { java.net.URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
        }
    }
    val bitmap = image
    if (bitmap == null) Text("در حال دریافت عکس…", color = GrayText, fontSize = 12.sp)
    else {
        androidx.compose.foundation.Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.FillWidth,
            modifier = Modifier.width(240.dp).clip(RoundedCornerShape(12.dp)).clickable { full = true })
        if (full) FullScreen({ full = false }) {
            val context = androidx.compose.ui.platform.LocalContext.current
            var scale by remember { mutableFloatStateOf(1f) }
            var shift by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
            androidx.compose.foundation.Image(bitmap.asImageBitmap(), null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            shift = if (scale == 1f) androidx.compose.ui.geometry.Offset.Zero else shift + pan
                        }
                    }
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = shift.x, translationY = shift.y))
            ViewerBar(url, "p2p.jpg", Modifier.align(Alignment.BottomCenter),
                save = { saveMedia(context, url, "p2p.jpg", "image/jpeg", false) },
                small = { saveMedia(context, url, "p2p-small.jpg", "image/jpeg", true) })
        }
    }
}

@Composable
private fun FullScreen(onClose: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            content()
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) { Text("✕", color = Color.White, fontSize = 24.sp) }
        }
    }
}

/** Downloads the video into the cache first, then plays it inside the app. */
@Composable
private fun VideoButton(url: String, poster: String = "") {
    val context = androidx.compose.ui.platform.LocalContext.current
    var open by remember { mutableStateOf(false) }
    Box(Modifier.size(240.dp, 140.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black).clickable { open = true }, contentAlignment = Alignment.Center) {
        if (poster.isNotBlank()) Poster(poster)
        PlayBadge()
    }
    if (open) FullScreen({ open = false }) {
        var file by remember { mutableStateOf<java.io.File?>(null) }
        var failed by remember { mutableStateOf(false) }
        LaunchedEffect(url) {
            file = withContext(Dispatchers.IO) {
                runCatching {
                    val target = java.io.File(context.cacheDir, "video-" + url.hashCode() + ".mp4")
                    if (!target.exists()) {
                        val part = java.io.File(target.path + ".part")
                        java.net.URL(url).openStream().use { input -> part.outputStream().use { input.copyTo(it) } }
                        part.renameTo(target)
                    }
                    target
                }.getOrNull()
            }
            failed = file == null
        }
        val ready = file
        if (ready == null) Text(if (failed) "ویدئو دریافت نشد" else "در حال دریافت…", color = Color.White, modifier = Modifier.align(Alignment.Center))
        else VideoScreen(ready)
        ViewerBar(url, "p2p.mp4", Modifier.align(Alignment.TopCenter).padding(top = 64.dp), save = { saveMedia(context, url, "p2p.mp4", "video/mp4", false) })
    }
}

/** Saves to Downloads in the background; `small` shrinks a photo first. */
private fun saveMedia(context: android.content.Context, url: String, name: String, mime: String, small: Boolean) {
    kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
        val message = try {
            withContext(Dispatchers.IO) {
                if (!small) download(context, url, name, mime)
                else {
                    val bitmap = java.net.URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }!!
                    val ratio = minOf(1f, 800f / maxOf(bitmap.width, bitmap.height))
                    val scaled = android.graphics.Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
                    val temp = java.io.File(context.cacheDir, "small.jpg")
                    temp.outputStream().use { scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 65, it) }
                    download(context, temp.toURI().toString(), name, mime)
                }
            }
            "در Downloads ذخیره شد"
        } catch (e: Exception) { e.message ?: "دریافت ناموفق بود" }
        android.widget.Toast.makeText(context.applicationContext, message, android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Save choices inside a message's long-press menu. */
@Composable
private fun SaveItems(body: String, close: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val plain = body.replaceFirst(replyPattern, "").replaceFirst(forwardPattern, "")
    val words = mediaPattern.replace(plain, "").trim()
    if (words.isNotEmpty()) DropdownMenuItem(text = { Text("ترجمه") }, onClick = {
        runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
            android.net.Uri.parse("https://translate.google.com/?sl=auto&tl=fa&text=" + android.net.Uri.encode(words.take(2000))))) }
        close()
    })
    val m = mediaPattern.find(plain) ?: return
    val (id, kind, name) = m.destructured
    val url = "$SERVER_URL/media/$id"
    val mime = when (kind) { "image" -> "image/jpeg"; "video" -> "video/mp4"; "audio" -> "audio/mp4"; else -> "application/octet-stream" }
    DropdownMenuItem(text = { Text(if (kind == "image") "ذخیره (کیفیت اصلی)" else "ذخیره") }, onClick = { saveMedia(context, url, name, mime, false); close() })
    if (kind == "image") DropdownMenuItem(text = { Text("ذخیره (کم‌حجم)") }, onClick = { saveMedia(context, url, "small-" + name, mime, true); close() })
}

/** Dragging a message from right to left answers it. */
@Composable
private fun SwipeToReply(onReply: () -> Unit, content: @Composable () -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    val latest by rememberUpdatedState(onReply)
    Box(Modifier.fillMaxWidth().graphicsLayer(translationX = drag).pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = { if (drag < -60.dp.toPx()) latest(); drag = 0f },
            onDragCancel = { drag = 0f },
        ) { change, amount -> change.consume(); drag = (drag + amount).coerceIn(-100.dp.toPx(), 0f) }
    }) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RoomMessages(
    modifier: Modifier, kind: String, roomId: Int, token: String, myHandle: String, posts: List<JSONObject>,
    canManage: Boolean, canReply: Boolean, allowForward: Boolean, target: Long, roomName: String, onReply: (String) -> Unit, onRemoved: (Long) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var menuFor by remember { mutableLongStateOf(0L) }
    var forwarding by remember { mutableStateOf<String?>(null) }
    var editPost by remember { mutableStateOf<JSONObject?>(null) }
    editPost?.let { p ->
        val old = p.optString("body")
        val media = mediaPattern.find(old)?.value
        var text by remember(p) { mutableStateOf(if (media != null) old.substringAfter('\n', "") else old) }
        AlertDialog(onDismissRequest = { editPost = null }, title = { Text("ویرایش") },
            text = { OutlinedTextField(text, { text = it.take(3500) }) },
            confirmButton = { TextButton(onClick = {
                val body = if (media == null) text else if (text.isBlank()) media else media + "\n" + text
                if (body.isNotBlank()) scope.launch {
                    val ok = runCatching { withContext(Dispatchers.IO) { apiRequest("/api/rooms/$kind/$roomId/messages/${p.optLong("id")}/edit", "POST", token, JSONObject().put("body", body)) } }.isSuccess
                    if (ok) editPost = null else android.widget.Toast.makeText(context, "ویرایش نشد", android.widget.Toast.LENGTH_SHORT).show()
                }
            }) { Text("ذخیره") } },
            dismissButton = { TextButton(onClick = { editPost = null }) { Text("انصراف") } })
    }
    LaunchedEffect(posts.lastOrNull()?.optLong("id"), target) {
        if (posts.isEmpty()) return@LaunchedEffect
        val wanted = posts.indexOfFirst { it.optLong("id") == target }
        list.scrollToItem(if (wanted >= 0) wanted else posts.lastIndex)
        runCatching {
            withContext(Dispatchers.IO) { apiRequest("/api/room-read", "POST", token, JSONObject().put("kind", kind).put("id", roomId).put("last", posts.last().optLong("id"))) }
        }
    }
    fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_SHORT).show()
    var reacted by remember(kind, roomId) { mutableStateOf(mapOf<Long, JSONArray>()) }
    fun addReaction(id: Long, emoji: String) {
        scope.launch { react(context, kind, id, emoji)?.let { reacted = reacted + (id to it) } }
    }
    LaunchedEffect(quoteJump) {
        if (quoteJump.isBlank()) return@LaunchedEffect
        val index = posts.indexOfLast {
            val author = it.optString("display_name").ifBlank { it.optString("handle") }.ifBlank { "کاربر" }
            (author + ": " + previewText(it.optString("body"))).replace("]", " ").replace("\n", " ").take(80) == quoteJump
        }
        if (index >= 0) list.animateScrollToItem(index) else toast("پیام اصلی پیدا نشد")
        quoteJump = ""
    }
    fun delete(id: Long, both: Boolean) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { apiRequest("/api/rooms/$kind/$roomId/messages/$id/delete", "POST", token, JSONObject().put("both", both)) }
                onRemoved(id)
            } catch (e: Exception) { toast(e.message ?: "حذف نشد") }
        }
    }
    LazyColumn(modifier.padding(horizontal = 10.dp), state = list, contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(posts, key = { it.optLong("id") }) { post ->
            val id = post.optLong("id")
            val body = post.optString("body")
            val mine = cleanHandle(post.optString("handle")) == cleanHandle(myHandle)
            val name = post.optString("display_name").ifBlank { post.optString("handle") }.ifBlank { "کاربر" }
            val quote = (name + ": " + previewText(body)).replace("]", " ").replace("\n", " ").take(80)
            SwipeToReply(onReply = { if (canReply) onReply(quote) }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.Start else Arrangement.End, verticalAlignment = Alignment.Bottom) {
                    if (mine) { Box(Modifier.clickable { profileOf = post.optString("handle") }) { RemoteAvatar(post.optString("avatar_url"), name, 34.dp) }; Spacer(Modifier.width(6.dp)) }
                    Box {
                        Column(Modifier.widthIn(max = 270.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (mine) themed(0xFF4C2FA8) else CardBackground)
                            .combinedClickable(onClick = {}, onLongClick = { menuFor = id }).padding(12.dp)) {
                            Text(name, color = Accent, fontSize = 12.sp)
                            if (body.startsWith("📊 ")) PollView(token, kind, post.optLong("id"), body) else MessageBody(body)
                ReactionRow(reacted[id] ?: post.optJSONArray("reactions")) { addReaction(id, it) }
                            if (kind == "channel") Comments(token, post.optLong("id"))
                            Text((if (kind == "channel") "👁 ${post.optInt("views")}  " else "") + clockText(post.optString("created_at")), color = GrayText, fontSize = 10.sp)
                        }
                        if (menuFor == id) MessageSheet({ menuFor = 0L },
                            reply = if (canReply) ({ onReply(quote); menuFor = 0L }) else null,
                            copy = if (!allowForward) null else ({ clipboard.setText(AnnotatedString(if (mediaPattern.containsMatchIn(body)) body.substringAfter('\n', "") else body.replaceFirst(replyPattern, ""))); menuFor = 0L }),
                            forward = if (!allowForward) null else ({
                                val plain = body.replaceFirst(replyPattern, "")
                                forwarding = if (forwardPattern.containsMatchIn(plain)) plain else "[[fwd:" + roomName.replace("]", " ").replace("~", " ") + (if (kind == "channel") "~$roomId~$id" else "") + "]]\n" + plain
                                menuFor = 0L }),
                            edit = if (mine || (kind == "channel" && canManage)) ({ editPost = post; menuFor = 0L }) else null, save = { SaveItems(body) { menuFor = 0L }; if (kind == "channel") { val host = androidx.compose.ui.platform.LocalContext.current; DropdownMenuItem(text = { Text("اشتراک لینک پست") }, onClick = { menuFor = 0L; sharePost(host, roomId, post.optLong("id")) }) }; if (kind == "group" && mine) SeenBy(token, roomId, post.optLong("id")) },
                            deleteMine = { menuFor = 0L; delete(id, false) },
                            deleteAll = if (mine || canManage) ({ menuFor = 0L; delete(id, true) }) else null,
                            react = { addReaction(id, it); menuFor = 0L },
                            pinIt = if (canManage) ({ pin(context, scope, "kind=$kind&id=$roomId", id); menuFor = 0L }) else null)
                    }
                    if (!mine) { Spacer(Modifier.width(6.dp)); Box(Modifier.clickable(enabled = post.optString("handle").isNotBlank()) { profileOf = post.optString("handle") }) { RemoteAvatar(post.optString("avatar_url"), name, 34.dp) } }
                }
            }
        }
        if (posts.isEmpty()) item { Text("هنوز پیامی منتشر نشده است.", color = GrayText) }
    }
    forwarding?.let { text ->
        ForwardDialog(token, myHandle, onClose = { forwarding = null }) { to ->
            forwarding = null
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { apiRequest("/api/messages", "POST", token, JSONObject().put("to", to).put("body", text)) }
                    toast("فوروارد شد")
                } catch (e: Exception) { toast(e.message ?: "خطا") }
            }
        }
    }
}

/** Saves into the phone's Downloads folder and returns its address. */
private fun download(context: android.content.Context, url: String, name: String, mime: String): android.net.Uri {
    check(android.os.Build.VERSION.SDK_INT >= 29) { "ذخیره به اندروید ۱۰ یا بالاتر نیاز دارد" }
    val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name)
        put(android.provider.MediaStore.Downloads.MIME_TYPE, mime)
    }
    val uri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
    java.net.URL(url).openStream().use { input -> context.contentResolver.openOutputStream(uri)!!.use { input.copyTo(it) } }
    return uri
}

@Composable
private fun FileAction(label: String, url: String, name: String, mime: String, open: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    TextButton(enabled = !busy, onClick = {
        busy = true
        scope.launch {
            val message = try {
                val uri = withContext(Dispatchers.IO) { download(context, url, name, mime) }
                if (open) context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW)
                    .setDataAndType(uri, mime).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
                "در Downloads ذخیره شد"
            } catch (e: Exception) { e.message ?: "دریافت ناموفق بود" }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            busy = false
        }
    }) { Text(if (busy) "…" else label, color = Accent, fontSize = 13.sp) }
}

@Composable private fun SaveButton(url: String, name: String, mime: String) = FileAction("⬇ ذخیره", url, name, mime, false)
@Composable private fun OpenButton(label: String, url: String, mime: String) = FileAction(label, url, "p2p-" + System.currentTimeMillis(), mime, true)

@Composable
private fun MessageBody(raw: String) {
    val once = onceMarker.find(raw)
    if (once != null) {
        OnceView(once.groupValues[1])
        return
    }
    val sticker = stickerMarker.find(raw)
    if (sticker != null) {
        GifView(sticker.groupValues[1])
        return
    }
    val gif = gifMarker.find(raw)
    if (gif != null) {
        GifView(gif.groupValues[1])
        DownloadButton(raw)
        return
    }
    if (raw.startsWith("🧩") && raw.length <= 10) {
        Text(raw.removePrefix("🧩"), fontSize = 64.sp)
        return
    }
    LinkPreview(raw)
    DownloadButton(raw)
    val quoted = replyPattern.find(raw)
    if (quoted != null) Text("↩ " + quoted.groupValues[1], color = TextWhite, fontSize = 12.sp, maxLines = 2,
        modifier = Modifier.padding(bottom = 4.dp).clip(RoundedCornerShape(8.dp)).background(Color(0x33FFFFFF))
            .clickable { quoteJump = quoted.groupValues[1] }.padding(horizontal = 8.dp, vertical = 4.dp))
    val unquoted = raw.replaceFirst(replyPattern, "")
    val forwarded = forwardPattern.find(unquoted)
    if (forwarded != null) {
        val source = forwarded.groupValues[1].split("~")
        val channel = source.getOrNull(1)?.toIntOrNull()
        Text("↪ فوروارد از " + source[0] + if (channel != null) " ‹" else "", color = Accent, fontSize = 12.sp,
            modifier = Modifier.clickable(enabled = channel != null) { jumpTo = channel!! to (source.getOrNull(2)?.toLongOrNull() ?: 0L) })
    }
    val body = unquoted.replaceFirst(forwardPattern, "")
    val m = mediaPattern.find(body)
    if (m == null) { SpoilerText(body); return }
    val (id, kind, name) = m.destructured
    val url = "$SERVER_URL/media/$id"
    Column {
        when (kind) {
            "image" -> RemoteImage(url)
            "video" -> VideoButton(url)
            "audio" -> VoicePlayer(url)
            else -> {
                val context = androidx.compose.ui.platform.LocalContext.current
                FileCard(url, name) { saveMedia(context, url, name, "application/octet-stream", false) }
            }
        }
        val caption = body.substring(m.range.last + 1).trim()
        if (caption.isNotBlank()) Text(caption, color = TextWhite, fontSize = 15.sp)
    }
}

// ---------- Channel: join by link, information page, members and admins ----------

private val permNames = listOf("info" to "تغییر مشخصات و عکس", "post" to "ارسال پیام", "delete" to "حذف پیام",
    "members" to "دیدن اعضا", "add" to "افزودن و حذف عضو", "admins" to "تعیین مدیر")

@Composable
private fun JoinChannel(token: String, onOpen: (JSONObject) -> Unit) {
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf(listOf<JSONObject>()) }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun invite() = query.contains("p2p://join/") || query.trim().matches(Regex("[a-f0-9]{16}"))
    LaunchedEffect(query) {
        note = ""
        if (query.trim().length < 2 || invite()) { found = emptyList(); return@LaunchedEffect }
        delay(400)
        found = withContext(Dispatchers.IO) {
            runCatching {
                val a = apiRequest("/api/search-channels?q=" + URLEncoder.encode(query.trim(), "UTF-8"), token = token).getJSONArray("channels")
                (0 until a.length()).map { a.getJSONObject(it) }
            }.getOrDefault(emptyList())
        }
    }
    OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text("پیدا کردن کانال: نام، @نشانی یا لینک دعوت") })
    if (query.isNotBlank() && invite()) Button(onClick = {
        scope.launch {
            try {
                val channel = withContext(Dispatchers.IO) { apiRequest("/api/find-channel", "POST", token, JSONObject().put("q", query.trim())).getJSONObject("channel") }
                query = ""; onOpen(channel)
            } catch (e: Exception) { note = e.message ?: "پیدا نشد" }
        }
    }) { Text("عضو شدن با لینک دعوت") }
    if (note.isNotBlank()) Text(note, color = themed(0xFFFF7777), fontSize = 12.sp)
    found.forEach { channel ->
        Row(Modifier.fillMaxWidth().clickable { query = ""; onOpen(channel) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteAvatar(channel.optString("avatar_url"), channel.optString("title"), 40.dp)
            Text("  " + channel.optString("title"), color = TextWhite, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChannelInfo(token: String, id: Int, info: JSONObject, perms: List<String>, onClose: () -> Unit, onChanged: () -> Unit, onLeft: () -> Unit) {
    BackHandler { onClose() }
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var members by remember { mutableStateOf(listOf<JSONObject>()) }
    var version by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var add by remember { mutableStateOf("") }
    var adminsOnly by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<JSONObject?>(null) }
    var description by remember(info) { mutableStateOf(info.optString("description")) }
    var username by remember(info) { mutableStateOf(info.optString("link").removePrefix("@")) }

    fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_SHORT).show()
    fun post(path: String, body: JSONObject, done: () -> Unit = {}) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { apiRequest("/api/channels/$id/$path", "POST", token, body) }
                version++; onChanged(); done()
            } catch (e: Exception) { toast(e.message ?: "خطا") }
        }
    }
    LaunchedEffect(version, perms) {
        if ("members" in perms) members = withContext(Dispatchers.IO) {
            runCatching {
                val a = apiRequest("/api/channels/$id/members", token = token).getJSONArray("members")
                (0 until a.length()).map { a.getJSONObject(it) }
            }.getOrDefault(emptyList())
        }
    }
    val photo = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                val marker = upload(token, withContext(Dispatchers.IO) { shrink(context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }) }, "channel.jpg", "image/jpeg")
                post("update", JSONObject().put("photo", mediaPattern.find(marker)!!.groupValues[1])) { toast("عکس تغییر کرد") }
            } catch (e: Exception) { toast(e.message ?: "ارسال عکس ناموفق بود") }
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            LazyColumn(Modifier.fillMaxSize().background(DarkBackground).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.Start)) { Text("✕", color = Accent, fontSize = 22.sp) }
                        Box {
                            RemoteAvatar(info.optString("avatar_url"), info.optString("title"), 110.dp)
                            if ("info" in perms) Box(Modifier.align(Alignment.BottomEnd).size(32.dp).background(Accent, CircleShape).clickable { photo.launch("image/*") },
                                contentAlignment = Alignment.Center) { Icon(Icons.Default.Edit, "تغییر عکس", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                        Text(info.optString("title"), color = TextWhite, fontSize = 22.sp)
                        Text(info.optInt("members").toString() + " عضو", color = GrayText)
                        val link = info.optString("link")
                        if (link.isNotBlank()) TextButton(onClick = { clipboard.setText(AnnotatedString(link)); toast("لینک کپی شد") }) { Text("\u2066" + link + "\u2069" + "  ⧉", color = Accent) }
                    }
                }
                item {
                    if ("info" in perms) {
                        OutlinedTextField(description, { description = it }, label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth())
                        if (info.optString("visibility") == "public") OutlinedTextField(username, { username = it }, label = { Text("نشانی عمومی (بدون @)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = { post("update", JSONObject().put("description", description).put("username", if (info.optString("visibility") == "public") username else "")) { toast("ذخیره شد") } }) { Text("ذخیره") }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("جلوگیری از اسکرین‌شات", color = TextWhite, modifier = Modifier.weight(1f))
                            ProtectToggle("kind=channel&id=$id", false)
                        }
                        ReactionToggle(id)
                        RulesBar(token, "channel", id)
                        RoomTools(token, "channel", id)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("اجازه فوروارد و کپی", color = TextWhite, modifier = Modifier.weight(1f))
                            Switch(!info.optBoolean("no_forward"), { post("update", JSONObject().put("no_forward", !it)) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("امضای پیام (نام نویسنده)", color = TextWhite, modifier = Modifier.weight(1f))
                            Switch(info.optBoolean("sign"), { post("update", JSONObject().put("sign", it)) })
                        }
                    } else Text(info.optString("description").ifBlank { "بدون توضیحات" }, color = GrayText)
                }
                if ("add" in perms) item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(add, { add = it }, label = { Text("افزودن عضو با شناسه") }, modifier = Modifier.weight(1f), singleLine = true)
                        TextButton(onClick = { post("members", JSONObject().put("action", "add").put("handle", cleanHandle(add))) { add = ""; toast("اضافه شد") } }) { Text("افزودن", color = Accent) }
                    }
                }
                if ("members" in perms) {
                    item {
                        Row {
                            TextButton(onClick = { adminsOnly = false }) { Text("اعضا", color = if (!adminsOnly) Accent else GrayText) }
                            TextButton(onClick = { adminsOnly = true }) { Text("مدیران", color = if (adminsOnly) Accent else GrayText) }
                        }
                        OutlinedTextField(search, { search = it }, placeholder = { Text("جستجوی عضو") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    }
                    val shown = members.filter { (!adminsOnly || it.optString("role") != "subscriber") &&
                        (search.isBlank() || it.optString("display_name").contains(search, true) || it.optString("handle").contains(search.removePrefix("@"), true)) }
                    items(shown, key = { it.optString("handle") }) { m ->
                        val role = m.optString("role")
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clickable { profileOf = m.optString("handle") }) { RemoteAvatar(m.optString("avatar_url"), m.optString("display_name"), 40.dp) }
                            Column(Modifier.weight(1f).clickable { profileOf = m.optString("handle") }.padding(horizontal = 8.dp)) {
                                Text(m.optString("display_name"), color = TextWhite)
                                Text(shownHandle(m.optString("handle")) + if (role == "owner") " • مالک" else if (role == "admin") " • مدیر" else "", color = GrayText, fontSize = 12.sp)
                            }
                            if (role != "owner" && "admins" in perms) TextButton(onClick = { editing = m }) { Text(if (role == "admin") "اختیارات" else "ارتقا", color = Accent) }
                            if (role != "owner" && "add" in perms) TextButton(onClick = { post("members", JSONObject().put("action", "remove").put("handle", m.optString("handle"))) }) { Text("حذف", color = themed(0xFFFF7777)) }
                        }
                    }
                }
                if (info.optString("role") != "owner") item {
                    Button(onClick = { post("leave", JSONObject()) { onLeft() } }, modifier = Modifier.fillMaxWidth()) { Text("ترک کانال") }
                }
            }
        }
    }

    editing?.let { m ->
        var chosen by remember(m) { mutableStateOf(m.optString("perms").split(",").filter { it.isNotBlank() }.toSet()) }
        fun save(admin: Boolean) {
            post("role", JSONObject().put("handle", m.optString("handle")).put("admin", admin).put("perms", chosen.joinToString(",")))
            editing = null
        }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("اختیارات " + m.optString("display_name")) },
            text = {
                Column {
                    permNames.forEach { (key, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(key in chosen, { on -> chosen = if (on) chosen + key else chosen - key })
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { save(true) }) { Text("ذخیره مدیر") } },
            dismissButton = { TextButton(onClick = { save(false) }) { Text("برکناری") } })
    }
}

/** A group or channel in a list: its newest message and how many are unread. */
@Composable
private fun RoomRow(room: JSONObject, fallback: String, stat: JSONObject?, menu: () -> Unit, open: () -> Unit) {
    val last = stat?.optString("last").orEmpty()
    val unread = stat?.optInt("unread") ?: 0
    Box {
        ListRow((if (isMuted((if (room.has("visibility")) "channel:" else "group:") + room.optInt("id"))) "🔕 " else "") + room.optString("title"), if (last.isBlank()) fallback else previewText(last).replace("\n", " "), room.optString("avatar_url"), menu, open)
        if (unread > 0) Box(Modifier.align(Alignment.CenterEnd).padding(end = 60.dp).background(Accent, CircleShape).padding(horizontal = 9.dp, vertical = 3.dp)) {
            Text(unread.toString(), color = Color.White, fontSize = 12.sp)
        }
    }
}

/** Anyone's profile, with a button to message them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonSheet(token: String, handle: String, onClose: () -> Unit, onMessage: () -> Unit) {
    var user by remember(handle) { mutableStateOf(JSONObject()) }
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(handle) {
        user = withContext(Dispatchers.IO) {
            runCatching {
                apiRequest("/api/users/search?handle=" + URLEncoder.encode(cleanHandle(handle), "UTF-8"), token = token).getJSONObject("user")
            }.getOrDefault(JSONObject())
        }
    }
    ModalBottomSheet(onClose, containerColor = CardBackground) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProfileHeader(user.optString("avatar_url"), user.optString("name"), shownHandle(handle))
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                QuickAction(Icons.Default.Send, "پیام دادن", onMessage)
                QuickAction(Icons.Default.ContentCopy, "کپی شناسه") { clipboard.setText(AnnotatedString("@" + cleanHandle(handle))) }
            }
            AboutCard(user.optString("bio"))
        }
    }
}

private fun vazir(): Typography {
    val f = androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Font(R.font.vazirmatn))
    val t = Typography()
    return t.copy(bodyLarge = t.bodyLarge.copy(fontFamily = f), bodyMedium = t.bodyMedium.copy(fontFamily = f), bodySmall = t.bodySmall.copy(fontFamily = f),
        labelLarge = t.labelLarge.copy(fontFamily = f), labelMedium = t.labelMedium.copy(fontFamily = f), labelSmall = t.labelSmall.copy(fontFamily = f),
        titleLarge = t.titleLarge.copy(fontFamily = f), titleMedium = t.titleMedium.copy(fontFamily = f), headlineSmall = t.headlineSmall.copy(fontFamily = f))
}

private fun report(context: android.content.Context, token: String, kind: String, target: String) {
    Thread {
        val ok = runCatching { apiRequest("/api/report", "POST", token, JSONObject().put("kind", kind).put("target", target)) }.isSuccess
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(context, if (ok) "گزارش ثبت شد" else "گزارش ارسال نشد", android.widget.Toast.LENGTH_SHORT).show()
        }
    }.start()
}

@Composable
private fun CameraButton(done: (ByteArray, String, String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var ask by remember { mutableStateOf(false) }
    val file = remember { java.io.File(context.cacheDir, "camera.bin") }
    val uri = remember { androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".camera", file) }
    val photo = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        if (ok) runCatching {
            val bytes = if (android.os.Build.VERSION.SDK_INT >= 28) {
                val bitmap = android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(file)) { decoder, info, _ ->
                    val big = maxOf(info.size.width, info.size.height)
                    if (big > 2000) decoder.setTargetSize(info.size.width * 2000 / big, info.size.height * 2000 / big)
                }
                java.io.ByteArrayOutputStream().also { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
            } else file.readBytes()
            done(bytes, "camera.jpg", "image/jpeg")
        }
    }
    val video = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CaptureVideo()) { ok ->
        if (ok) done(file.readBytes(), "camera.mp4", "video/mp4")
    }
    val allow = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { if (it) ask = true }
    IconButton(onClick = { allow.launch(android.Manifest.permission.CAMERA) }) { Icon(Icons.Default.PhotoCamera, "دوربین", tint = Accent) }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Text("دوربین") },
        confirmButton = { TextButton(onClick = { ask = false; runCatching { photo.launch(uri) } }) { Text("عکس") } },
        dismissButton = { TextButton(onClick = { ask = false; runCatching { video.launch(uri) } }) { Text("ویدیو") } })
}

private fun voiceUrls(bodies: List<String>) = bodies.mapNotNull { body ->
    mediaPattern.find(body)?.destructured?.let { (id, kind, _) -> if (kind == "audio") "$SERVER_URL/media/$id" else null }
}
