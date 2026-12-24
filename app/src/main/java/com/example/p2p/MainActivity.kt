package com.example.p2p

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val SERVER_URL =
    "https://p2p-backend.qsd6rxkknrxgl7sq7wy02bfzc.workers.dev"

private val DarkBackground = Color(0xFF080D18)
private val CardBackground = Color(0xFF111C2E)
private val NeonBlue = Color(0xFF168BFF)
private val TextWhite = Color(0xFFEAF2FF)
private val GrayText = Color(0xFF9BAAC0)

private fun cleanHandle(value: String): String =
    value.trim().lowercase().removePrefix("@").trim()

private fun shownHandle(value: String): String =
    "@" + cleanHandle(value)

private fun apiRequest(
    path: String,
    method: String = "GET",
    token: String? = null,
    body: JSONObject? = null
): JSONObject {
    val connection = URL("$SERVER_URL$path")
        .openConnection() as HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 20000
        connection.readTimeout = 20000
        connection.setRequestProperty("Content-Type", "application/json")

        if (!token.isNullOrBlank()) {
            connection.setRequestProperty("Authorization", "Bearer $token")
        }

        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use {
                it.write(body.toString().toByteArray(Charsets.UTF_8))
            }
        }

        val status = connection.responseCode
        val stream = if (status in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }
        val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
        val result = if (response.isNotBlank()) JSONObject(response) else JSONObject()

        if (status !in 200..299) {
            throw Exception(result.optString("error", "خطای سرور: $status"))
        }
        return result
    } finally {
        connection.disconnect()
    }
}

data class Conversation(
    val handle: String,
    val name: String,
    val lastMessage: String,
    val createdAt: String,
    val isMine: Boolean
)

data class ChatMessage(
    val id: Long,
    val from: String,
    val body: String,
    val createdAt: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("p2p_profile", MODE_PRIVATE)

        setContent {
            MaterialTheme {
                var token by remember {
                    mutableStateOf(prefs.getString("token", "") ?: "")
                }
                var name by remember {
                    mutableStateOf(prefs.getString("name", "") ?: "")
                }
                var handle by remember {
                    mutableStateOf(prefs.getString("handle", "") ?: "")
                }
                var selectedUser by remember { mutableStateOf("") }

                if (token.isBlank()) {
                    AuthScreen { newToken, newName, newHandle ->
                        token = newToken
                        name = newName
                        handle = newHandle
                        prefs.edit()
                            .putString("token", newToken)
                            .putString("name", newName)
                            .putString("handle", newHandle)
                            .apply()
                    }
                } else if (selectedUser.isNotBlank()) {
                    ChatScreen(
                        token = token,
                        myHandle = handle,
                        otherHandle = selectedUser,
                        onBack = { selectedUser = "" }
                    )
                } else {
                    HomeScreen(
                        name = name,
                        handle = handle,
                        token = token,
                        onOpenChat = { selectedUser = cleanHandle(it) },
                        onLogout = {
                            prefs.edit().clear().apply()
                            token = ""
                            name = ""
                            handle = ""
                            selectedUser = ""
                        }
                    )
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
    var confirmPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(DarkBackground)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("P2P", color = NeonBlue, fontSize = 46.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            if (registerMode) "ساخت حساب کاربری" else "ورود به حساب کاربری",
            color = TextWhite,
            fontSize = 22.sp
        )
        Spacer(Modifier.height(25.dp))

        if (registerMode) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("نام شما") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = handle,
            onValueChange = { handle = cleanHandle(it) },
            label = { Text("شناسه کاربری") },
            placeholder = { Text("مثلاً soheil123") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (registerMode) {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it },
                label = { Text("تکرار رمز عبور") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        Spacer(Modifier.height(20.dp))
        Button(
            enabled = !loading,
            onClick = {
                val clean = cleanHandle(handle)
                when {
                    clean.isBlank() -> message = "شناسه را وارد کنید"
                    !clean.matches(Regex("[a-z0-9_]{3,24}")) ->
                        message = "شناسه نامعتبر است"
                    password.isBlank() -> message = "رمز عبور را وارد کنید"
                    registerMode && name.trim().length < 2 ->
                        message = "نام باید حداقل ۲ حرف باشد"
                    registerMode && password.length < 10 ->
                        message = "رمز باید حداقل ۱۰ کاراکتر باشد"
                    registerMode && password != confirmPassword ->
                        message = "رمزها یکسان نیستند"
                    else -> {
                        loading = true
                        message = "در حال اتصال به سرور..."
                        val requestName = name.trim()
                        val requestPassword = password
                        val isRegister = registerMode

                        Thread {
                            var resultToken = ""
                            var resultName = ""
                            var resultHandle = ""
                            var error = ""
                            try {
                                val body = JSONObject().apply {
                                    put("handle", clean)
                                    put("password", requestPassword)
                                    if (isRegister) put("name", requestName)
                                }
                                val result = apiRequest(
                                    path = if (isRegister) "/api/register" else "/api/login",
                                    method = "POST",
                                    body = body
                                )
                                resultToken = result.optString("token")
                                val user = result.optJSONObject("user") ?: JSONObject()
                                resultName = user.optString(
                                    "name",
                                    user.optString("display_name", requestName)
                                )
                                resultHandle = cleanHandle(user.optString("handle", clean))
                                if (resultToken.isBlank()) error = "سرور توکن ورود را ارسال نکرد"
                                if (resultHandle.isBlank()) error = "شناسه کاربر دریافت نشد"
                            } catch (e: Exception) {
                                error = e.message ?: "خطای نامشخص"
                            }
                            mainHandler.post {
                                loading = false
                                if (error.isBlank()) {
                                    onAuthenticated(resultToken, resultName, resultHandle)
                                } else {
                                    message = error
                                }
                            }
                        }.start()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White
                )
            } else {
                Text(if (registerMode) "ثبت‌نام" else "ورود")
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(message, color = NeonBlue)
        TextButton(onClick = {
            registerMode = !registerMode
            message = ""
        }) {
            Text(
                if (registerMode) "قبلاً حساب ساخته‌اید؟ ورود"
                else "حساب ندارید؟ ثبت‌نام کنید",
                color = NeonBlue
            )
        }
    }
}

@Composable
fun HomeScreen(
    name: String,
    handle: String,
    token: String,
    onOpenChat: (String) -> Unit,
    onLogout: () -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var searchHandle by remember { mutableStateOf("") }
    var searchMessage by remember { mutableStateOf("") }
    var searchLoading by remember { mutableStateOf(false) }
    var foundHandle by remember { mutableStateOf("") }
    var foundName by remember { mutableStateOf("") }
    var conversations by remember { mutableStateOf(listOf<Conversation>()) }
    var conversationsLoading by remember { mutableStateOf(false) }
    var conversationsError by remember { mutableStateOf("") }

    fun loadConversations() {
        conversationsLoading = true
        Thread {
            var loaded = listOf<Conversation>()
            var error = ""
            try {
                val result = apiRequest(
                    path = "/api/conversations",
                    token = token
                )
                val array = result.optJSONArray("conversations") ?: JSONArray()
                val list = mutableListOf<Conversation>()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val peer = cleanHandle(item.optString("handle"))
                    if (peer.isBlank()) continue
                    list.add(
                        Conversation(
                            handle = peer,
                            name = item.optString("name", peer),
                            lastMessage = item.optString("last_message"),
                            createdAt = item.optString("created_at"),
                            isMine = item.optBoolean("is_mine")
                        )
                    )
                }
                loaded = list
            } catch (e: Exception) {
                error = e.message ?: "خطا در دریافت گفتگوها"
            }
            mainHandler.post {
                conversationsLoading = false
                if (error.isBlank()) {
                    conversations = loaded
                    conversationsError = ""
                } else {
                    conversationsError = error
                }
            }
        }.start()
    }

    LaunchedEffect(token) {
        loadConversations()
        while (true) {
            delay(15000)
            loadConversations()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(DarkBackground)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("P2P", color = NeonBlue, fontSize = 34.sp)
            TextButton(onClick = onLogout) {
                Text("خروج", color = GrayText)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardBackground),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("سلام $name", color = TextWhite, fontSize = 21.sp)
                Spacer(Modifier.height(5.dp))
                Text(shownHandle(handle), color = NeonBlue, fontSize = 15.sp)
            }
        }

        Spacer(Modifier.height(22.dp))
        Text("جست‌وجوی کاربران", color = TextWhite, fontSize = 20.sp)
        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = searchHandle,
            onValueChange = {
                searchHandle = it
                foundHandle = ""
                foundName = ""
                searchMessage = ""
            },
            label = { Text("شناسه کاربر") },
            placeholder = { Text("مثلاً soheil123") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(10.dp))
        Button(
            enabled = !searchLoading,
            onClick = {
                val query = cleanHandle(searchHandle)
                when {
                    query.isBlank() -> searchMessage = "شناسه را وارد کنید"
                    query == cleanHandle(handle) ->
                        searchMessage = "این شناسه متعلق به خودتان است"
                    !query.matches(Regex("[a-z0-9_]{3,24}")) ->
                        searchMessage = "شناسه نامعتبر است"
                    else -> {
                        searchLoading = true
                        searchMessage = "در حال جست‌وجو..."
                        Thread {
                            var error = ""
                            var peer = ""
                            var peerName = ""
                            try {
                                val encoded = URLEncoder.encode(query, "UTF-8")
                                val result = apiRequest(
                                    path = "/api/users/search?handle=$encoded",
                                    token = token
                                )
                                val user = result.optJSONObject("user") ?: result
                                peer = cleanHandle(user.optString("handle"))
                                peerName = user.optString(
                                    "name",
                                    user.optString("display_name", peer)
                                )
                                if (peer.isBlank()) error = "کاربری با این شناسه پیدا نشد"
                            } catch (e: Exception) {
                                error = e.message ?: "خطا در جست‌وجو"
                            }
                            mainHandler.post {
                                searchLoading = false
                                if (error.isBlank()) {
                                    foundHandle = peer
                                    foundName = peerName
                                    searchMessage = "کاربر پیدا شد"
                                } else {
                                    searchMessage = error
                                }
                            }
                        }.start()
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            if (searchLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White
                )
            } else Text("جست‌وجو")
        }

        if (searchMessage.isNotBlank()) {
            Spacer(Modifier.height(7.dp))
            Text(searchMessage, color = NeonBlue, fontSize = 13.sp)
        }

        if (foundHandle.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBackground),
                modifier = Modifier.fillMaxWidth()
                    .padding(top = 8.dp)
                    .clickable { onOpenChat(foundHandle) }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(foundName, color = TextWhite)
                        Text(shownHandle(foundHandle), color = GrayText)
                    }
                    Text("شروع گفتگو", color = NeonBlue)
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("گفتگوها", color = TextWhite, fontSize = 21.sp)
            TextButton(onClick = { loadConversations() }) {
                Text("تازه‌سازی", color = NeonBlue)
            }
        }

        when {
            conversationsLoading && conversations.isEmpty() -> {
                Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NeonBlue)
                }
            }
            conversationsError.isNotBlank() && conversations.isEmpty() -> {
                Text(conversationsError, color = Color(0xFFFF7777))
            }
            conversations.isEmpty() -> {
                Text(
                    "هنوز گفتگویی ندارید. شناسه یک کاربر را جست‌وجو کنید و پیام بدهید؛ گفتگو بعد از ارسال پیام اینجا نمایش داده می‌شود.",
                    color = GrayText,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(conversations, key = { it.handle }) { conversation ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardBackground),
                            shape = RoundedCornerShape(15.dp),
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable { onOpenChat(conversation.handle) }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        conversation.name.ifBlank { shownHandle(conversation.handle) },
                                        color = TextWhite,
                                        fontSize = 17.sp
                                    )
                                    Text(shownHandle(conversation.handle), color = NeonBlue, fontSize = 12.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(
                                        (if (conversation.isMine) "شما: " else "") +
                                            conversation.lastMessage,
                                        color = GrayText,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                                Text("›", color = NeonBlue, fontSize = 28.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    token: String,
    myHandle: String,
    otherHandle: String,
    onBack: () -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    fun loadMessages() {
        Thread {
            var loaded = listOf<ChatMessage>()
            var error = ""
            try {
                val encoded = URLEncoder.encode(cleanHandle(otherHandle), "UTF-8")
                val result = apiRequest(
                    path = "/api/messages?with=$encoded&after=0",
                    token = token
                )
                val array = result.optJSONArray("messages") ?: JSONArray()
                val list = mutableListOf<ChatMessage>()
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    list.add(
                        ChatMessage(
                            id = item.optLong("id"),
                            from = cleanHandle(item.optString("from")),
                            body = item.optString("body"),
                            createdAt = item.optString("created_at")
                        )
                    )
                }
                loaded = list
            } catch (e: Exception) {
                error = e.message ?: "خطا در دریافت پیام‌ها"
            }
            mainHandler.post {
                if (error.isBlank()) {
                    messages = loaded
                    errorMessage = ""
                } else errorMessage = error
            }
        }.start()
    }

    LaunchedEffect(otherHandle) {
        loadMessages()
        while (true) {
            delay(7000)
            loadMessages()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(DarkBackground)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(CardBackground).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("بازگشت", color = NeonBlue) }
            Column(Modifier.weight(1f)) {
                Text(shownHandle(otherHandle), color = TextWhite, fontSize = 18.sp)
                Text("گفتگوی خصوصی", color = GrayText, fontSize = 12.sp)
            }
            TextButton(onClick = { loadMessages() }) {
                Text("تازه‌سازی", color = NeonBlue)
            }
        }

        if (errorMessage.isNotBlank()) {
            Text(errorMessage, color = Color(0xFFFF7777), modifier = Modifier.padding(10.dp))
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val mine = cleanHandle(msg.from) == cleanHandle(myHandle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) Color(0xFF123E68) else CardBackground
                        ),
                        modifier = Modifier.widthIn(max = 300.dp).padding(vertical = 4.dp)
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(msg.body, color = TextWhite, fontSize = 15.sp)
                            if (msg.createdAt.isNotBlank()) {
                                Spacer(Modifier.height(5.dp))
                                Text(msg.createdAt, color = GrayText, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().background(CardBackground).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("پیام خود را بنویسید") },
                modifier = Modifier.weight(1f),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            Button(
                enabled = !sending && input.isNotBlank(),
                onClick = {
                    val textToSend = input.trim()
                    if (textToSend.isNotBlank()) {
                        sending = true
                        input = ""
                        Thread {
                            var error = ""
                            try {
                                val body = JSONObject().apply {
                                    put("to", cleanHandle(otherHandle))
                                    put("body", textToSend)
                                }
                                apiRequest(
                                    path = "/api/messages",
                                    method = "POST",
                                    token = token,
                                    body = body
                                )
                            } catch (e: Exception) {
                                error = e.message ?: "خطا در ارسال پیام"
                            }
                            mainHandler.post {
                                sending = false
                                if (error.isNotBlank()) {
                                    errorMessage = error
                                    input = textToSend
                                } else {
                                    errorMessage = ""
                                    loadMessages()
                                }
                            }
                        }.start()
                    }
                }
            ) {
                Text("ارسال")
            }
        }
    }
}
