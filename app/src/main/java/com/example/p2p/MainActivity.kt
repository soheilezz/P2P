package com.example.p2p

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF070D18)
private val Surface = Color(0xFF101B2B)
private val Surface2 = Color(0xFF16263A)
private val Neon = Color(0xFF20B8FF)
private val TextMain = Color(0xFFEAF6FF)
private val TextMuted = Color(0xFF8EA7BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("p2p_profile", MODE_PRIVATE)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Neon,
                    background = Bg,
                    surface = Surface,
                    onPrimary = Bg,
                    onBackground = TextMain,
                    onSurface = TextMain
                )
            ) {
                P2PApp(
                    savedName = prefs.getString("name", "").orEmpty(),
                    savedHandle = prefs.getString("handle", "").orEmpty(),
                    onSaveProfile = { name, handle ->
                        prefs.edit().putString("name", name).putString("handle", handle).apply()
                    }
                )
            }
        }
    }
}

private data class DemoChat(
    val title: String,
    val handle: String,
    val preview: String,
    val kind: String,
    val unread: Int = 0
)

@Composable
private fun P2PApp(
    savedName: String,
    savedHandle: String,
    onSaveProfile: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(savedName) }
    var handle by remember { mutableStateOf(savedHandle) }
    var registered by remember { mutableStateOf(savedName.isNotBlank() && savedHandle.isNotBlank()) }
    var activeChat by remember { mutableStateOf<DemoChat?>(null) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val messages = remember { mutableStateMapOf<String, MutableList<String>>() }
    val chats = remember {
        mutableStateListOf(
            DemoChat("گفت‌وگوی نمونه", "@demo", "به P2P خوش آمدی", "خصوصی", 1),
            DemoChat("دوستان", "@friends", "این یک گروه نمایشی است", "گروه"),
            DemoChat("کانال اخبار", "@news", "پست نمونه کانال", "کانال")
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
        if (!registered) {
            RegisterScreen(
                onRegister = { n, h ->
                    name = n
                    handle = h
                    onSaveProfile(n, h)
                    registered = true
                }
            )
        } else if (activeChat != null) {
            ChatScreen(
                chat = activeChat!!,
                messages = messages[activeChat!!.handle].orEmpty(),
                draft = draft,
                onDraftChange = { draft = it },
                onBack = { activeChat = null; draft = "" },
                onSend = {
                    if (draft.isNotBlank()) {
                        val list = messages[activeChat!!.handle]?.toMutableList() ?: mutableListOf()
                        list.add(draft.trim())
                        messages[activeChat!!.handle] = list
                        draft = ""
                    }
                }
            )
        } else {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("P2P", color = Neon, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("پیام‌رسان شخصی تو", color = TextMuted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(name, color = TextMain, fontWeight = FontWeight.SemiBold)
                        Text(handle, color = Neon, fontSize = 12.sp)
                    }
                }

                Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 10.dp, bottom = 14.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                    ) {
                        if (showSearch) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                                placeholder = { Text("جست‌وجوی گفتگو") },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors = fieldColors()
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("همه", "خصوصی", "گروه‌ها", "کانال‌ها").forEach { label ->
                                Surface(color = Surface2, shape = RoundedCornerShape(30.dp)) {
                                    Text(label, color = if (label == "همه") Neon else TextMuted,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp), fontSize = 11.sp)
                                }
                            }
                        }
                        Text("گفتگوها", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 10.dp))
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(chats.filter {
                                query.isBlank() || it.title.contains(query, true) || it.handle.contains(query, true)
                            }) { chat ->
                                ChatRow(chat) { activeChat = chat }
                            }
                        }
                        Surface(
                            color = Color(0xFF0D2438),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text("اتصال نزدیک", color = Neon, fontWeight = FontWeight.Bold)
                                Text("کشف دستگاه‌های اطراف در نسخه بعدی فعال می‌شود.", color = TextMuted, fontSize = 11.sp)
                            }
                        }
                    }

                    Spacer(Modifier.width(10.dp))
                    Column(
                        Modifier.width(54.dp).fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
                            .background(Surface2),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(8.dp))
                        RailButton(Icons.Default.Search, "جست‌وجو") { showSearch = !showSearch }
                        RailButton(Icons.Default.Add, "گفتگوی جدید") { showAdd = true }
                        RailButton(Icons.Default.Settings, "تنظیمات") { showSettings = true }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var newId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("گفتگوی جدید", color = TextMain) },
            text = {
                Column {
                    Text("شناسه مخاطب را وارد کن؛ در این نسخه فقط گفتگوی نمایشی ساخته می‌شود.", color = TextMuted)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(newId, { newId = it }, label = { Text("شناسه مثل @ali") }, singleLine = true, colors = fieldColors())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val id = newId.trim().let { if (it.startsWith("@")) it else "@$it" }
                    if (id.length > 1) {
                        val item = DemoChat(id.removePrefix("@"), id, "گفتگوی تازه", "خصوصی")
                        chats.add(0, item)
                        activeChat = item
                    }
                    showAdd = false
                }) { Text("ایجاد", color = Neon) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("انصراف") } },
            containerColor = Surface
        )
    }

    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("تنظیمات P2P", color = TextMain) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("حساب: $name", color = TextMain)
                    Text("شناسه محلی: $handle", color = Neon)
                    Text("نسخه فعلی نمایشی است؛ ورود امن، بازیابی حساب و ارتباط شبکه‌ای هنوز پیاده‌سازی نشده‌اند.", color = TextMuted)
                }
            },
            confirmButton = { TextButton(onClick = { showSettings = false }) { Text("بستن", color = Neon) } },
            containerColor = Surface
        )
    }
}

@Composable
private fun RegisterScreen(onRegister: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Bg).padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("P2P", color = Neon, fontSize = 42.sp, fontWeight = FontWeight.Black)
        Text("شروع یک ارتباط تازه", color = TextMuted, modifier = Modifier.padding(bottom = 24.dp))
        OutlinedTextField(name, { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام نمایشی") }, singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(handle, { handle = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شناسه کاربری؛ مثل soheil") }, singleLine = true, colors = fieldColors())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(password, { password = it }, modifier = Modifier.fillMaxWidth(), label = { Text("رمز عبور (نمایشی)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = fieldColors())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(confirm, { confirm = it }, modifier = Modifier.fillMaxWidth(), label = { Text("تکرار رمز عبور") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = fieldColors())
        if (error.isNotBlank()) Text(error, color = Color(0xFFFF7777), modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = {
                val clean = handle.trim().removePrefix("@").lowercase()
                error = when {
                    name.isBlank() -> "نام را وارد کن."
                    !clean.matches(Regex("[a-z0-9_]{3,20}")) -> "شناسه باید ۳ تا ۲۰ حرف انگلیسی، عدد یا _ باشد."
                    password.length < 6 -> "رمز نمایشی باید حداقل ۶ نویسه باشد."
                    password != confirm -> "تکرار رمز با رمز عبور یکسان نیست."
                    else -> ""
                }
                if (error.isBlank()) onRegister(name.trim(), "@$clean")
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Bg),
            shape = RoundedCornerShape(16.dp)
        ) { Text("ساخت پروفایل نمایشی", fontWeight = FontWeight.Bold) }
        Text(
            "توجه: این فرم هنوز حساب واقعی نمی‌سازد. شناسه یکتا و بازیابی پس از حذف برنامه به سرور امن نیاز دارد.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
private fun ChatRow(chat: DemoChat, onClick: () -> Unit) {
    Surface(
        color = Surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF123B59)), contentAlignment = Alignment.Center) {
                Text(chat.title.take(1), color = Neon, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(chat.title, color = TextMain, fontWeight = FontWeight.SemiBold)
                Text(chat.handle, color = Neon, fontSize = 11.sp)
                Text(chat.preview, color = TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (chat.unread > 0) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(Neon), contentAlignment = Alignment.Center) {
                    Text(chat.unread.toString(), color = Bg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun RegisterScreen(onRegister: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(Bg).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("P2P", color = Neon, fontSize = 42.sp, fontWeight = FontWeight.Black)
        Text("ساخت حساب واقعی", color = TextMuted)

        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            name, { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("نام نمایشی") },
            colors = fieldColors()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            handle, { handle = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("شناسه مثل soheil") },
            colors = fieldColors()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            password, { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            colors = fieldColors()
        )

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            confirm, { confirm = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("تکرار رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            colors = fieldColors()
        )

        if (error.isNotBlank()) {
            Text(error, color = Color.Red, modifier = Modifier.padding(8.dp))
        }

        Spacer(Modifier.height(16.dp))

        Button(
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                val clean = handle.trim().removePrefix("@").lowercase()

                when {
                    name.trim().length < 2 ->
                        error = "نام را درست وارد کن."

                    !clean.matches(Regex("[a-z0-9_]{3,24}")) ->
                        error = "شناسه باید ۳ تا ۲۴ حرف انگلیسی، عدد یا _ باشد."

                    password.length < 10 ->
                        error = "رمز باید حداقل ۱۰ نویسه باشد."

                    password != confirm ->
                        error = "رمزها یکسان نیستند."

                    else -> {
                        error = ""
                        loading = true

                        Thread {
                            var success = false
                            var result = "اتصال به سرور برقرار نشد."

                            try {
                                val url = URL(
                                    "https://p2p-backend.qsd6rxkknrxgl7sq7wy02bfzc.workers.dev/api/register"
                                )

                                val connection =
                                    url.openConnection() as HttpURLConnection

                                connection.requestMethod = "POST"
                                connection.connectTimeout = 15000
                                connection.readTimeout = 15000
                                connection.doOutput = true

                                connection.setRequestProperty(
                                    "Content-Type",
                                    "application/json"
                                )

                                val body = JSONObject()
                                    .put("name", name.trim())
                                    .put("handle", clean)
                                    .put("password", password)
                                    .toString()

                                connection.outputStream.use {
                                    it.write(body.toByteArray(Charsets.UTF_8))
                                }

                                val code = connection.responseCode

                                val stream =
                                    if (code in 200..299)
                                        connection.inputStream
                                    else
                                        connection.errorStream

                                val response = stream
                                    ?.bufferedReader()
                                    ?.use { it.readText() }
                                    .orEmpty()

                                val json = JSONObject(response)

                                success = code in 200..299 &&
                                    json.optBoolean("ok")

                                result = if (success) {
                                    "ثبت‌نام موفق بود!"
                                } else {
                                    json.optString(
                                        "error",
                                        "ثبت‌نام ناموفق بود."
                                    )
                                }

                                connection.disconnect()

                            } catch (e: Exception) {
                                result = "خطای اتصال: ${e.message ?: "نامشخص"}"
                            }

                            Handler(Looper.getMainLooper()).post {
                                loading = false

                                if (success) {
                                    onRegister(name.trim(), "@$clean")
                                } else {
                                    error = result
                                }
                            }
                        }.start()
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = Neon,
                contentColor = Bg
            )
        ) {
            Text(
                if (loading) "در حال ثبت‌نام..." else "ثبت‌نام واقعی"
            )
        }
    }
}
