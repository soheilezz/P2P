package com.example.p2p

import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Poll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private suspend fun api(token: String, path: String, body: JSONObject? = null): JSONObject? = withContext(Dispatchers.IO) {
    runCatching { apiRequest(path, if (body == null) "GET" else "POST", token, body) }.getOrNull()
}

@Composable
private fun Choices(title: String, choices: List<Pair<String, Int>>, onClose: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(onDismissRequest = onClose, title = { Text(title) },
        text = { Column { choices.forEach { (name, value) -> TextButton(onClick = { onPick(value) }) { Text(name) } } } },
        confirmButton = { TextButton(onClick = onClose) { Text("انصراف") } })
}

/** 15, 39: send later. */
@Composable
fun ScheduleButton(token: String, target: JSONObject, text: String, onDone: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TextButton(onClick = { open = true }) { Text("⏰ ارسال بعداً", color = Accent, fontSize = 12.sp) }
    if (open) Choices("چه وقت ارسال شود؟", listOf("۱۰ دقیقه دیگر" to 10, "۱ ساعت دیگر" to 60, "۸ ساعت دیگر" to 480, "فردا همین ساعت" to 1440), { open = false }) { minutes ->
        open = false
        scope.launch {
            val ok = api(token, "/api/schedule", JSONObject(target.toString()).put("body", text).put("minutes", minutes)) != null
            android.widget.Toast.makeText(context, if (ok) "زمان‌بندی شد" else "زمان‌بندی نشد", android.widget.Toast.LENGTH_SHORT).show()
            if (ok) onDone()
        }
    }
}

/** 10: disappearing messages. */
@Composable
fun TimerButton(token: String, handle: String) {
    var open by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val names = listOf("خاموش" to 0, "۱ ساعت" to 3600, "۱ روز" to 86400, "۱ هفته" to 604800)
    LaunchedEffect(handle) { api(token, "/api/ttl?with=" + java.net.URLEncoder.encode(handle, "UTF-8"))?.let { seconds = it.optInt("seconds") } }
    TextButton(onClick = { open = true }) { Text("⏳ " + (names.firstOrNull { it.second == seconds }?.first ?: ""), color = Accent, fontSize = 12.sp) }
    if (open) Choices("پیام‌های ناپدیدشونده", names, { open = false }) { value ->
        open = false
        scope.launch { if (api(token, "/api/ttl", JSONObject().put("to", handle).put("seconds", value)) != null) seconds = value }
    }
}

/** 28: rules, shown once as a welcome to whoever opens the room. */
@Composable
fun RulesBar(token: String, kind: String, id: Int) {
    var rules by remember(kind, id) { mutableStateOf("") }
    var canEdit by remember(kind, id) { mutableStateOf(false) }
    var open by remember(kind, id) { mutableStateOf(false) }
    var draft by remember(kind, id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val prefs = LocalContext.current.getSharedPreferences("ui", 0)
    LaunchedEffect(kind, id) {
        api(token, "/api/rules?kind=$kind&id=$id")?.let {
            rules = it.optString("text"); draft = rules; canEdit = it.optBoolean("can_edit")
            if (rules.isNotBlank() && prefs.getString("rules:$kind:$id", "") != rules) open = true
        }
    }
    if (rules.isNotBlank() || canEdit) TextButton(onClick = { open = true }) { Text("📜 قوانین و خوش‌آمد", color = Accent, fontSize = 12.sp) }
    fun close() { open = false; prefs.edit().putString("rules:$kind:$id", rules).apply() }
    if (open) AlertDialog(onDismissRequest = { close() }, title = { Text("خوش آمدید") },
        text = { if (canEdit) OutlinedTextField(draft, { draft = it.take(1000) }) else Text(rules) },
        confirmButton = { TextButton(onClick = {
            if (!canEdit) close() else scope.launch {
                if (api(token, "/api/rules", JSONObject().put("kind", kind).put("id", id).put("text", draft)) != null) { rules = draft; close() }
            }
        }) { Text(if (canEdit) "ذخیره" else "باشه") } })
}

/** 34: who has seen a group message. */
@Composable
fun SeenBy(token: String, room: Int, message: Long) {
    var names by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DropdownMenuItem(text = { Text("دیده‌شده توسط…") }, onClick = { scope.launch {
        val list = api(token, "/api/readers?room=$room&message=$message")?.optJSONArray("names")
        names = if (list == null) "دریافت نشد" else (0 until list.length()).joinToString("\n") { list.getString(it) }.ifBlank { "هنوز کسی ندیده" }
    } })
    names?.let { AlertDialog(onDismissRequest = { names = null }, title = { Text("دیده‌شده توسط") }, text = { Text(it) },
        confirmButton = { TextButton(onClick = { names = null }) { Text("بستن") } }) }
}

/** 27, 41: a poll is an ordinary message: "📊 question" then one option per line. */
@Composable
fun PollButton(onSend: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("") }
    TextButton(onClick = { open = true }) { Icon(Icons.Default.Poll, null, tint = Accent); Spacer(Modifier.width(8.dp)); Text("نظرسنجی") }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("نظرسنجی تازه") },
        text = { Column {
            OutlinedTextField(question, { question = it.take(200) }, label = { Text("سؤال") })
            OutlinedTextField(options, { options = it.take(600) }, label = { Text("گزینه‌ها، هر کدام در یک خط") }, minLines = 3)
        } },
        confirmButton = { TextButton(onClick = {
            val lines = options.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(8)
            if (question.isNotBlank() && lines.size >= 2) {
                onSend("📊 " + question.trim().replace("\n", " ") + "\n" + lines.joinToString("\n"))
                open = false; question = ""; options = ""
            }
        }) { Text("ارسال") } })
}

@Composable
fun PollView(token: String, kind: String, id: Long, body: String) {
    var votes by remember(id) { mutableStateOf<JSONObject?>(null) }
    var mine by remember(id) { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    fun show(r: JSONObject?) { if (r != null) { votes = r.optJSONObject("votes"); mine = r.optInt("mine", -1) } }
    LaunchedEffect(id) { while (true) { show(api(token, "/api/poll?kind=$kind&id=$id")); kotlinx.coroutines.delay(15000) } }
    val lines = body.lines()
    val total = lines.drop(1).indices.sumOf { votes?.optInt(it.toString()) ?: 0 }
    Column(Modifier.widthIn(min = 230.dp, max = 300.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Icon(Icons.Default.Poll, null, tint = Accent)
            Spacer(Modifier.width(8.dp))
            Text(lines.first().removePrefix("📊 "), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        lines.drop(1).forEachIndexed { index, option ->
            val count = votes?.optInt(index.toString()) ?: 0
            val share = if (total == 0) 0f else count.toFloat() / total
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).border(1.dp, if (mine == index) Accent else Accent.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .clickable { scope.launch { show(api(token, "/api/poll", JSONObject().put("kind", kind).put("id", id).put("choice", index))) } }.padding(10.dp)) {
                Row { Text((if (mine == index) "✓ " else "") + option, Modifier.weight(1f)); Text("${(share * 100).toInt()}٪", fontSize = 12.sp) }
                LinearProgressIndicator(progress = { share }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), color = Accent)
            }
        }
        Text("$total رأی", fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** 32, 33, 40: manager tools and channel statistics. */
@Composable
fun RoomTools(token: String, kind: String, id: Int) {
    var info by remember(kind, id) { mutableStateOf<JSONObject?>(null) }
    var open by remember(kind, id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(kind, id, open) { api(token, "/api/room-tools?kind=$kind&id=$id")?.let { info = it } }
    val data = info ?: return
    if (!data.optBoolean("manager")) return
    TextButton(onClick = { open = true }) { Text("🛠 مدیریت و آمار", color = Accent, fontSize = 12.sp) }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("مدیریت و آمار") },
        text = { androidx.compose.foundation.lazy.LazyColumn {
            item {
                Text("اعضا: ${data.optInt("members")}   پیام‌ها: ${data.optInt("posts")}" + if (kind == "channel") "   بازدیدها: ${data.optInt("views")}" else "")
                listOf("no_photo" to "ممنوعیت عکس و ویدیو", "no_voice" to "ممنوعیت ویس", "no_link" to "ممنوعیت لینک").forEach { (key, name) ->
                    if (kind == "group") Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        Switch(data.optBoolean(key), { on -> scope.launch {
                            api(token, "/api/room-tools", JSONObject().put("kind", kind).put("id", id).put("key", key).put("on", on))?.let { info = it }
                        } })
                    }
                }
                if (kind == "group") { JoinRequests(token, id); AdminRights(token, id) }
                Text("گزارش کارهای مدیران")
            }
            val log = data.optJSONArray("log")
            items(log?.length() ?: 0) { Text(log!!.getString(it), fontSize = 12.sp) }
        } },
        confirmButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}

/** 8 */
@Composable
fun NoAddSwitch(token: String) {
    var on by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { api(token, "/api/no-add")?.let { on = it.optBoolean("on") } }
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("کسی مرا مستقیم به گروه یا کانال اضافه نکند", Modifier.weight(1f))
        Switch(on, { value -> scope.launch { api(token, "/api/no-add", JSONObject().put("on", value))?.let { on = it.optBoolean("on") } } })
    }
}

/** 24: tap to preview, so a link is never fetched without asking. */
@Composable
fun LinkPreview(text: String) {
    val url = remember(text) { Regex("""https?://\S+""").find(text)?.value } ?: return
    var title by remember(url) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    TextButton(onClick = { scope.launch {
        title = withContext(Dispatchers.IO) {
            runCatching {
                val connection = java.net.URL(url).openConnection().apply { connectTimeout = 8000; readTimeout = 8000 }
                val html = connection.getInputStream().bufferedReader().use { r -> val chunk = CharArray(60000); var n = 0
                    while (n < chunk.size) { val got = r.read(chunk, n, chunk.size - n); if (got < 0) break; n += got }
                    String(chunk, 0, n) }
                Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)?.groupValues?.get(1)
                    ?.let { android.text.Html.fromHtml(it, 0).toString().trim().take(200) }
            }.getOrNull() ?: "پیش‌نمایشی پیدا نشد"
        }
    } }) { Text("🔗 " + (title ?: "پیش‌نمایش لینک"), color = Accent, fontSize = 12.sp) }
}

/** 37 */
@Composable
fun Comments(token: String, post: Long) {
    var open by remember(post) { mutableStateOf(false) }
    var lines by remember(post) { mutableStateOf(listOf<String>()) }
    var draft by remember(post) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun show(r: JSONObject?): Boolean {
        val list = r?.optJSONArray("comments") ?: return false
        lines = (0 until list.length()).map { list.getString(it) }
        return true
    }
    TextButton(onClick = { open = true; scope.launch { show(api(token, "/api/comments?post=$post")) } }) { Text("💬 نظرها", color = Accent, fontSize = 12.sp) }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("نظرها") },
        text = { Column {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 260.dp)) { items(lines.size) { Text(lines[it], Modifier.padding(vertical = 4.dp)) } }
            OutlinedTextField(draft, { draft = it.take(500) }, label = { Text("نظر شما") })
        } },
        confirmButton = { TextButton(onClick = { if (draft.isNotBlank()) scope.launch {
            if (show(api(token, "/api/comments", JSONObject().put("post", post).put("text", draft)))) draft = ""
        } }) { Text("ارسال") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}

/** 2: signed-in devices. */
@Composable
fun Sessions(token: String) {
    var list by remember { mutableStateOf<org.json.JSONArray?>(null) }
    var open by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    TextButton(onClick = { open = true; scope.launch { list = api(token, "/api/sessions")?.optJSONArray("sessions") } }) { Text("📱 دستگاه‌های واردشده") }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("دستگاه‌ها") },
        text = { androidx.compose.foundation.lazy.LazyColumn { items(list?.length() ?: 0) { i ->
            val s = list!!.getJSONObject(i)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(s.optString("device") + "\n" + s.optString("created").take(10), Modifier.weight(1f))
                if (s.optBoolean("current")) Text("همین گوشی") else TextButton(onClick = { scope.launch {
                    api(token, "/api/sessions", JSONObject().put("id", s.optString("id")))?.let { list = it.optJSONArray("sessions") }
                } }) { Text("خروج") }
            }
        } } },
        confirmButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}

suspend fun registerDevice(token: String) {
    if (token.isNotBlank()) api(token, "/api/device", JSONObject().put("device", android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL))
}

/** 31: join requests waiting for a group manager. */
@Composable
fun JoinRequests(token: String, group: Int) {
    var data by remember { mutableStateOf<JSONObject?>(null) }
    val scope = rememberCoroutineScope()
    fun send(body: JSONObject) { scope.launch { api(token, "/api/join-requests", body.put("group", group))?.let { data = it } } }
    LaunchedEffect(group) { api(token, "/api/join-requests?group=$group")?.let { data = it } }
    val info = data ?: return
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("تأیید عضویت توسط مدیر", Modifier.weight(1f))
        Switch(info.optBoolean("on"), { send(JSONObject().put("on", it)) })
    }
    val waiting = info.optJSONArray("waiting") ?: return
    for (i in 0 until waiting.length()) {
        val handle = waiting.getString(i)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("@$handle", Modifier.weight(1f))
            TextButton(onClick = { send(JSONObject().put("handle", handle).put("accept", true)) }) { Text("قبول") }
            TextButton(onClick = { send(JSONObject().put("handle", handle).put("accept", false)) }) { Text("رد") }
        }
    }
}

/** 61: send a contact or the current approximate location as an ordinary message. */
@Composable
fun ShareButtons(onSend: (String) -> Unit) {
    val context = LocalContext.current
    var contact by remember { mutableStateOf<String?>(null) }
    fun location() {
        val manager = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
        val found = try { manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time } } catch (_: SecurityException) { null }
        if (found != null) onSend("📍 https://maps.google.com/?q=${found.latitude},${found.longitude}")
        else android.widget.Toast.makeText(context, "موقعیت پیدا نشد؛ مکان گوشی را روشن کن و یک بار نقشه را باز کن", android.widget.Toast.LENGTH_LONG).show()
    }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { if (it) location() }
    TextButton(onClick = { contact = "" }) { Text("👤 مخاطب", color = Accent, fontSize = 12.sp) }
    TextButton(onClick = { ask.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }) { Text("📍 موقعیت", color = Accent, fontSize = 12.sp) }
    contact?.let { value ->
        AlertDialog(onDismissRequest = { contact = null }, title = { Text("ارسال مخاطب") },
            text = { OutlinedTextField(value, { contact = it.take(40) }, label = { Text("شناسه کاربر") }) },
            confirmButton = { TextButton(onClick = {
                if (value.isNotBlank()) { onSend("👤 @" + value.trim().removePrefix("@")); contact = null }
            }) { Text("ارسال") } })
    }
}

/** 75: the server says which version is newest. */
@Composable
fun VersionNotice() {
    val context = LocalContext.current
    var url by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).let {
            @Suppress("DEPRECATION") it.versionCode }
        api("", "/api/version")?.let { if (it.optInt("code") > installed) url = it.optString("url") }
    }
    if (url.isNotBlank()) AlertDialog(onDismissRequest = { url = "" }, title = { Text("نسخه جدید آمد") }, text = { Text("برای دریافت امکانات تازه برنامه را به‌روز کن.") },
        confirmButton = { TextButton(onClick = { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) } }) { Text("دانلود") } },
        dismissButton = { TextButton(onClick = { url = "" }) { Text("بعداً") } })
}

/** 7 */
@Composable
fun PrivacySwitches(token: String) {
    var data by remember { mutableStateOf(JSONObject()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { api(token, "/api/visibility")?.let { data = it } }
    listOf("hide_seen" to "مخفی کردن آخرین بازدید و آنلاین بودن", "hide_photo" to "مخفی کردن عکس پروفایل در چت خصوصی").forEach { (key, name) ->
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f))
            Switch(data.optBoolean(key), { on -> scope.launch { api(token, "/api/visibility", JSONObject().put("key", key).put("on", on))?.let { data = it } } })
        }
    }
}

/** 81: visible only to the account named in the server's ADMIN_HANDLE secret. */
@Composable
fun AdminPanel(token: String) {
    var data by remember { mutableStateOf<JSONObject?>(null) }
    var open by remember { mutableStateOf(false) }
    var handle by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) { api(token, "/api/admin")?.let { data = it } }
    val info = data ?: return
    TextButton(onClick = { open = true }) { Text("🛡 پنل مدیریت") }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("مدیریت — ${info.optInt("users")} کاربر") },
        text = { Column {
            OutlinedTextField(handle, { handle = it }, label = { Text("شناسه کاربر") })
            Row { listOf("مسدود" to true, "رفع مسدودی" to false).forEach { (name, on) ->
                TextButton(onClick = { scope.launch { api(token, "/api/admin", JSONObject().put("handle", handle).put("suspend", on))?.let { data = it; handle = "" } } }) { Text(name) }
            } }
            val lines = info.optJSONArray("lines")
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 300.dp)) { items(lines?.length() ?: 0) { Text(lines!!.getString(it), fontSize = 12.sp) } }
        } },
        confirmButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}

/** 1: optional second password, asked at sign-in. */
@Composable
fun SecondPassword(token: String) {
    var on by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }
    var old by remember { mutableStateOf("") }
    var fresh by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) { api(token, "/api/second")?.let { on = it.optBoolean("on") } }
    TextButton(onClick = { open = true }) { Text("🔐 رمز دوم: " + if (on) "فعال" else "خاموش") }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("رمز دوم") },
        text = { Column {
            if (on) OutlinedTextField(old, { old = it }, label = { Text("رمز دوم فعلی") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            OutlinedTextField(fresh, { fresh = it }, label = { Text("رمز تازه (خالی یعنی خاموش)") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            Text("اگر فراموشش کنی راهی برای بازیابی نیست.", fontSize = 12.sp)
        } },
        confirmButton = { TextButton(onClick = { scope.launch {
            val r = api(token, "/api/second", JSONObject().put("old", old).put("new", fresh))
            if (r != null) { on = r.optBoolean("on"); open = false; old = ""; fresh = "" }
            else android.widget.Toast.makeText(context, "ذخیره نشد؛ رمز فعلی را ببین (رمز تازه حداقل ۶ حرف)", android.widget.Toast.LENGTH_LONG).show()
        } }) { Text("ذخیره") } })
}

/** 3: one-time codes that reset a forgotten password. */
@Composable
fun BackupCodes(token: String) {
    var open by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var codes by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current
    TextButton(onClick = { open = true }) { Text("🗝 کدهای پشتیبان") }
    if (open) AlertDialog(onDismissRequest = { open = false; codes = ""; password = "" }, title = { Text("کدهای پشتیبان") },
        text = { Column {
            if (codes.isEmpty()) OutlinedTextField(password, { password = it }, label = { Text("رمز عبور فعلی") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            else Text("این‌ها را جای امنی نگه دار؛ دوباره نشان داده نمی‌شوند.\n\n$codes")
        } },
        confirmButton = { TextButton(onClick = {
            if (codes.isNotEmpty()) clipboard.setText(androidx.compose.ui.text.AnnotatedString(codes))
            else scope.launch {
                val list = api(token, "/api/backup-codes", JSONObject().put("password", password))?.optJSONArray("codes")
                if (list == null) android.widget.Toast.makeText(context, "رمز درست نیست", android.widget.Toast.LENGTH_SHORT).show()
                else codes = (0 until list.length()).joinToString("\n") { list.getString(it) }
            }
        }) { Text(if (codes.isEmpty()) "ساخت کدها" else "کپی") } })
}

@Composable
fun ForgotPassword() {
    var open by remember { mutableStateOf(false) }
    var handle by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TextButton(onClick = { open = true }) { Text("رمز را فراموش کرده‌ام", color = Accent) }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("بازیابی رمز") },
        text = { Column {
            OutlinedTextField(handle, { handle = it }, label = { Text("شناسه") })
            OutlinedTextField(code, { code = it }, label = { Text("کد پشتیبان") })
            OutlinedTextField(password, { password = it }, label = { Text("رمز تازه (حداقل ۱۰ حرف)") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        } },
        confirmButton = { TextButton(onClick = { scope.launch {
            val ok = api("", "/api/recover", JSONObject().put("handle", handle).put("code", code).put("password", password)) != null
            android.widget.Toast.makeText(context, if (ok) "رمز عوض شد؛ وارد شوید" else "نشد؛ شناسه، کد و طول رمز را ببین", android.widget.Toast.LENGTH_LONG).show()
            if (ok) { open = false; code = ""; password = "" }
        } }) { Text("تغییر رمز") } })
}

/** True while the open conversation has screenshot protection: nothing is saved from it. */
var chatProtected by mutableStateOf(false)

private fun downloadsDir(context: android.content.Context) = java.io.File(context.cacheDir, "downloads").apply { mkdirs() }

/** 77: keep a copy on the phone; the server copy stays, so it can be downloaded again. */
@Composable
fun DownloadButton(raw: String) {
    val match = remember(raw) { Regex("""\[\[media:([a-f0-9-]{36})\|(image|video|audio|file)\|([^\]|]*)\]\]""").find(raw) } ?: return
    if (chatProtected || onceMarker.containsMatchIn(raw)) return
    val (id, _, name) = match.destructured
    val context = LocalContext.current
    val file = java.io.File(downloadsDir(context), id.take(8) + "_" + name.replace('/', '_').takeLast(80))
    var busy by remember(id) { mutableStateOf(false) }
    var saved by remember(id) { mutableStateOf(false) }
    saved = file.exists()
    val scope = rememberCoroutineScope()
    fun toast(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    TextButton(enabled = !busy, onClick = {
        if (file.exists()) runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".camera", file)
            val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onFailure { toast("برنامه‌ای برای باز کردن این فایل نیست") }
        else scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) {
                val part = java.io.File(file.path + ".part")
                try {
                    val connection = java.net.URL("$SERVER_URL/media/$id").openConnection() as java.net.HttpURLConnection
                    connection.connectTimeout = 15000; connection.readTimeout = 30000
                    if (connection.responseCode != 200) false
                    else { connection.inputStream.use { input -> part.outputStream().use { input.copyTo(it) } }; part.renameTo(file) }
                } catch (_: java.io.IOException) { false } finally { part.delete() }
            }
            busy = false
            saved = file.exists()
            if (!ok) toast("دانلود نشد")
        }
    }) { Text(if (busy) "در حال دانلود…" else if (saved) "📂 باز کردن" else "⬇ دانلود", color = Accent, fontSize = 12.sp) }
}

@Composable
fun DownloadsCleaner() {
    val context = LocalContext.current
    var size by remember { mutableLongStateOf(downloadsDir(context).listFiles()?.sumOf { it.length() } ?: 0L) }
    TextButton(onClick = { downloadsDir(context).listFiles()?.forEach { it.delete() }; size = 0L }) {
        Text("🧹 پاک کردن دانلودها (" + String.format("%.1f", size / 1048576.0) + " مگابایت)")
    }
}

/** 5: keep several signed-in accounts and switch between them. */
@Composable
fun Accounts() {
    val context = LocalContext.current
    val profile = context.getSharedPreferences("p2p_profile", 0)
    val store = context.getSharedPreferences("accounts", 0)
    var open by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    val current = profile.getString("handle", "") ?: ""
    fun use(saved: JSONObject?) {
        store.edit().putString(current, JSONObject().put("token", profile.getString("token", "")).put("name", profile.getString("name", "")).toString()).apply()
        val editor = profile.edit().clear()
        if (saved != null) editor.putString("token", saved.optString("token")).putString("name", saved.optString("name")).putString("handle", saved.optString("handle"))
        editor.commit()
        (context as? android.app.Activity)?.recreate()
    }
    TextButton(onClick = { open = true }) { Text("👥 حساب‌ها") }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("حساب‌ها") },
        text = { Column {
            version
            Text("● $current")
            store.all.keys.filter { it != current }.forEach { handle ->
                Row {
                    TextButton(onClick = { use(JSONObject(store.getString(handle, "{}")!!).put("handle", handle)) }) { Text("ورود با $handle") }
                    TextButton(onClick = { store.edit().remove(handle).commit(); version++ }) { Text("حذف") }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { use(null) }) { Text("افزودن حساب") } })
}

/** 12: set by the private chat; the next photo is sent as view-once. */
var sendOnce by mutableStateOf(false)

@Composable
fun OnceButton() {
    TextButton(onClick = { sendOnce = !sendOnce }) { Text(if (sendOnce) "① عکس بعدی یک‌بار دیدنی ✓" else "① یک‌بار دیدنی", color = Accent, fontSize = 12.sp) }
}

val onceMarker = Regex("""\[\[media:([a-f0-9-]{36})\|image\|once_[^\]|]*\]\]""")

@Composable
fun OnceView(id: String) {
    var picture by remember(id) { mutableStateOf<android.graphics.Bitmap?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    TextButton(onClick = { scope.launch {
        val loaded = withContext(Dispatchers.IO) {
            runCatching { java.net.URL("$SERVER_URL/media/$id").openStream().use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
        }
        // The server deletes the photo before it is shown, and only for the recipient.
        if (loaded != null && api(sessionToken, "/api/view-once", JSONObject().put("id", id)) != null) picture = loaded
        else android.widget.Toast.makeText(context, "فقط گیرنده، و فقط یک بار، می‌تواند ببیند", android.widget.Toast.LENGTH_SHORT).show()
    } }) { Text("👁 مشاهده‌ی یک‌بار", color = themed(0xFFF1EEFF)) }
    picture?.let { bitmap ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { picture = null },
            properties = androidx.compose.ui.window.DialogProperties(securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn)) {
            androidx.compose.foundation.Image(bitmap.asImageBitmap(), null, Modifier.fillMaxWidth())
        }
    }
}

/** 29: the owner narrows what one group admin may do. */
@Composable
fun AdminRights(token: String, group: Int) {
    var handle by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var members by remember { mutableStateOf(true) }
    var delete by remember { mutableStateOf(true) }
    Text("دسترسی مدیر (فقط مالک)")
    OutlinedTextField(handle, { handle = it }, label = { Text("شناسه مدیر") })
    listOf("مدیریت اعضا" to true, "حذف پیام دیگران" to false).forEach { (name, isMembers) ->
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f))
            Switch(if (isMembers) members else delete, { if (isMembers) members = it else delete = it })
        }
    }
    TextButton(onClick = { scope.launch {
        val ok = api(token, "/api/admin-perms", JSONObject().put("group", group).put("handle", handle).put("members", members).put("delete", delete)) != null
        android.widget.Toast.makeText(context, if (ok) "ذخیره شد" else "فقط مالک، برای یک مدیر", android.widget.Toast.LENGTH_SHORT).show()
    } }) { Text("ذخیره دسترسی") }
}

var attachExtras by mutableStateOf<@Composable (() -> Unit) -> Unit>({})

val stickerMarker = Regex("""\[\[media:([a-f0-9-]{36})\|image\|(once_)?sticker_[^\]|]*\]\]""")

/** 60: stickers made from the person's own pictures. */
@Composable
fun StickerButton(token: String, onSend: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder = remember { java.io.File(context.filesDir, "stickers").apply { mkdirs() } }
    var open by remember { mutableStateOf(false) }
    var files by remember { mutableStateOf(folder.listFiles()?.toList() ?: emptyList()) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) runCatching {
            val source = context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it) }
            val scale = 384f / maxOf(source.width, source.height)
            val small = android.graphics.Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1), (source.height * scale).toInt().coerceAtLeast(1), true)
            java.io.File(folder, "sticker_${System.currentTimeMillis()}.png").outputStream().use { small.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            files = folder.listFiles()?.toList() ?: emptyList()
        }
    }
    TextButton(onClick = { open = true }) {
        Icon(Icons.Default.EmojiEmotions, null, tint = Accent); Spacer(Modifier.width(8.dp)); Text("استیکر")
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("استیکرهای من") },
        text = { Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
            files.chunked(3).forEach { row -> Row { row.forEach { file ->
                val picture = remember(file) { android.graphics.BitmapFactory.decodeFile(file.path)?.asImageBitmap() }
                if (picture != null) androidx.compose.foundation.Image(picture, null, Modifier.size(84.dp).padding(4.dp).clickable {
                    open = false
                    scope.launch { runCatching { onSend(upload(token, file.readBytes(), file.name, "image/png")) }
                        .onFailure { android.widget.Toast.makeText(context, "استیکر ارسال نشد", android.widget.Toast.LENGTH_SHORT).show() } }
                })
            } } }
            if (files.isEmpty()) Text("با «افزودن» از عکس‌های خودت استیکر بساز.")
        } },
        confirmButton = { TextButton(onClick = { pick.launch("image/*") }) { Text("＋ افزودن") } })
}

val gifMarker = Regex("""\[\[media:([a-f0-9-]{36})\|image\|[^\]|]*\.(gif|GIF)\]\]""")

/** 60: animated GIF (Android 9 and newer; older phones see the still picture). */
@Composable
fun GifView(id: String) {
    var drawable by remember(id) { mutableStateOf<android.graphics.drawable.Drawable?>(null) }
    LaunchedEffect(id) {
        if (android.os.Build.VERSION.SDK_INT < 28) drawable = withContext(Dispatchers.IO) { runCatching { java.net.URL("$SERVER_URL/media/$id").openStream().use { android.graphics.drawable.Drawable.createFromStream(it, id) } }.getOrNull() }
        else drawable = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = java.net.URL("$SERVER_URL/media/$id").readBytes()
                android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes)))
            }.getOrNull()
        }
    }
    androidx.compose.ui.viewinterop.AndroidView(factory = { android.widget.ImageView(it).apply { adjustViewBounds = true } },
        modifier = Modifier.size(220.dp), update = { view ->
            view.setImageDrawable(drawable)
            if (android.os.Build.VERSION.SDK_INT >= 28) (drawable as? android.graphics.drawable.AnimatedImageDrawable)?.start()
        })
}

/** 43: a link to one channel post. */
var openedLink by mutableStateOf("")

fun sharePost(context: android.content.Context, channel: Int, post: Long) {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
        .putExtra(android.content.Intent.EXTRA_TEXT, "$SERVER_URL/p/$channel/$post")
    context.startActivity(android.content.Intent.createChooser(send, "اشتراک لینک پست"))
}

@Composable
fun LinkedPost(token: String) {
    val match = Regex("""^p2p://post/(\d+)/(\d+)$""").find(openedLink) ?: return
    val (channel, post) = match.destructured
    var text by remember(openedLink) { mutableStateOf("در حال دریافت…") }
    LaunchedEffect(openedLink, token) {
        text = api(token, "/api/post?channel=$channel&post=$post")?.optString("text") ?: "برای دیدن این پست اول باید عضو کانال باشی."
    }
    AlertDialog(onDismissRequest = { openedLink = "" }, title = { Text("پست کانال") }, text = { Text(text) },
        confirmButton = { TextButton(onClick = { openedLink = "" }) { Text("بستن") } })
}

/** 50: fetch a Telegram post's file through the download server into the phone's Download folder. */
@Composable
fun TelegramDownload(token: String, postUrl: String) {
    val match = Regex("""t\.me/([A-Za-z0-9_]+)/(\d+)""").find(postUrl) ?: return
    val (channel, number) = match.destructured
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun say(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
    TextButton(onClick = { scope.launch {
        val server = api("", "/api/version")?.optString("dl").orEmpty().trimEnd('/')
        if (!server.startsWith("https://")) { say("سرور دانلود هنوز تنظیم نشده"); return@launch }
        try {
            val name = "${channel}_$number"
            val request = android.app.DownloadManager.Request(android.net.Uri.parse("$server/file/$channel/$number"))
                .addRequestHeader("Authorization", "Bearer $token")
                .setTitle(name)
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            // Ask the server for the real file name first, so the saved file keeps its extension.
            val real = withContext(Dispatchers.IO) {
                val head = java.net.URL("$server/file/$channel/$number").openConnection() as java.net.HttpURLConnection
                head.requestMethod = "HEAD"; head.setRequestProperty("Authorization", "Bearer $token")
                head.connectTimeout = 15000; head.readTimeout = 20000
                check(head.responseCode == 200)
                head.getHeaderField("Content-Disposition")?.substringAfter("UTF-8''", "").also { head.disconnect() }
            }?.let { java.net.URLDecoder.decode(it.replace("+", "%2B"), "UTF-8").replace('/', '_') }?.ifBlank { null } ?: name
            if (android.os.Build.VERSION.SDK_INT >= 29) request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, real)
            else request.setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, real)
            (context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager).enqueue(request)
            say("دانلود شروع شد")
        } catch (e: Exception) {
            say("فایلی پیدا نشد یا دانلود شروع نشد")
        }
    } }) { Text("⬇ فایل", color = Accent, fontSize = 12.sp) }
}
