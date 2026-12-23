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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import org.json.JSONArray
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

private fun apiRequest(
    path: String,
    method: String = "GET",
    token: String? = null,
    body: JSONObject? = null
): JSONObject {

    val connection =
        URL("$SERVER_URL$path").openConnection() as HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        if (!token.isNullOrBlank()) {
            connection.setRequestProperty(
                "Authorization",
                "Bearer $token"
            )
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

        val response = stream
            ?.bufferedReader()
            ?.use { it.readText() }
            ?: ""

        val result = if (response.isNotBlank()) {
            JSONObject(response)
        } else {
            JSONObject()
        }

        if (status !in 200..299) {
            throw Exception(
                result.optString(
                    "error",
                    "خطای سرور: $status"
                )
            )
        }

        return result

    } finally {
        connection.disconnect()
    }
}

data class ChatMessage(
    val id: Long,
    val from: String,
    val body: String,
    val createdAt: String
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences(
            "p2p_profile",
            MODE_PRIVATE
        )

        setContent {

            MaterialTheme {

                var token by remember {
                    mutableStateOf(
                        prefs.getString("token", "") ?: ""
                    )
                }

                var name by remember {
                    mutableStateOf(
                        prefs.getString("name", "") ?: ""
                    )
                }

                var handle by remember {
                    mutableStateOf(
                        prefs.getString("handle", "") ?: ""
                    )
                }

                var selectedUser by remember {
                    mutableStateOf("")
                }

                if (token.isBlank()) {

                    AuthScreen(
                        onAuthenticated = {
                                newToken,
                                newName,
                                newHandle ->

                            token = newToken
                            name = newName
                            handle = newHandle

                            prefs.edit()
                                .putString("token", newToken)
                                .putString("name", newName)
                                .putString("handle", newHandle)
                                .apply()
                        }
                    )

                } else if (selectedUser.isNotBlank()) {

                    ChatScreen(
                        token = token,
                        myHandle = handle,
                        otherHandle = selectedUser,
                        onBack = {
                            selectedUser = ""
                        }
                    )

                } else {

                    HomeScreen(
                        name = name,
                        handle = handle,
                        token = token,

                        onOpenChat = {
                            selectedUser = it
                        },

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
fun AuthScreen(
    onAuthenticated: (String, String, String) -> Unit
) {

    val mainHandler = remember {
        Handler(Looper.getMainLooper())
    }

    var registerMode by remember {
        mutableStateOf(true)
    }

    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    var message by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),

        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "P2P",
            color = NeonBlue,
            fontSize = 46.sp
        )

        Spacer(Modifier.height(8.dp))

        Text(
            if (registerMode) {
                "ساخت حساب کاربری"
            } else {
                "ورود به حساب کاربری"
            },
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
            onValueChange = {
                handle = it.lowercase()
                    .replace("@", "")
                    .trim()
            },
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

                val cleanHandle = handle.trim()

                when {

                    cleanHandle.isBlank() ->
                        message = "شناسه را وارد کنید"

                    !cleanHandle.matches(
                        Regex("[a-z0-9_]{3,24}")
                    ) ->
                        message = "شناسه نامعتبر است"

                    password.isBlank() ->
                        message = "رمز عبور را وارد کنید"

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

                                    put("handle", cleanHandle)
                                    put("password", requestPassword)

                                    if (isRegister) {
                                        put("name", requestName)
                                    }
                                }

                                val result = apiRequest(
                                    path = if (isRegister) {
                                        "/api/register"
                                    } else {
                                        "/api/login"
                                    },
                                    method = "POST",
                                    body = body
                                )

                                resultToken = result.optString("token")

                                val user = result.getJSONObject("user")

                                resultName = user.optString(
                                    "name",
                                    user.optString("display_name", requestName)
                                )

                                resultHandle = user.optString("handle")

                                if (resultToken.isBlank()) {
                                    error = "سرور توکن ورود را ارسال نکرد"
                                }

                                if (resultHandle.isBlank()) {
                                    error = "شناسه کاربر از سرور دریافت نشد"
                                }

                            } catch (e: Exception) {

                                error = e.message ?: "خطای نامشخص"
                            }

                            mainHandler.post {

                                loading = false

                                if (error.isBlank()) {

                                    onAuthenticated(
                                        resultToken,
                                        resultName,
                                        resultHandle
                                    )

                                } else {

                                    message = error
                                }
                            }

                        }.start()
                    }
                }
            },

            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = Color.White
                )
            } else {
                Text(
                    if (registerMode) "ثبت‌نام" else "ورود"
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = message,
            color = if (message.isNotBlank()) {
                NeonBlue
            } else {
                GrayText
            }
        )

        Spacer(Modifier.height(20.dp))

        TextButton(
            onClick = {
                registerMode = !registerMode
                message = ""
            }
        ) {

            Text(
                if (registerMode) {
                    "قبلاً حساب ساخته‌اید؟ ورود"
                } else {
                    "حساب ندارید؟ ثبت‌نام کنید"
                },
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

    val mainHandler = remember {
        Handler(Looper.getMainLooper())
    }

    var searchHandle by remember {
        mutableStateOf("")
    }

    var searchMessage by remember {
        mutableStateOf("")
    }

    var loading by remember {
        mutableStateOf(false)
    }

    var foundHandle by remember {
        mutableStateOf("")
    }

    var foundName by remember {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(20.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "P2P",
                color = NeonBlue,
                fontSize = 32.sp
            )

            TextButton(onClick = onLogout) {
                Text(
                    "خروج",
                    color = GrayText
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(
                containerColor = CardBackground
            ),
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(18.dp)
            ) {

                Text(
                    "سلام $name",
                    color = TextWhite,
                    fontSize = 21.sp
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    "@$handle",
                    color = NeonBlue,
                    fontSize = 15.sp
                )
            }
        }

        Spacer(Modifier.height(25.dp))

        Text(
            "جست‌وجوی کاربران",
            color = TextWhite,
            fontSize = 20.sp
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = searchHandle,
            onValueChange = {
                searchHandle = it
                    .lowercase()
                    .replace("@", "")
                    .trim()

                foundHandle = ""
                foundName = ""
                searchMessage = ""
            },
            label = {
                Text("شناسه کاربر")
            },
            placeholder = {
                Text("مثلاً soheil123")
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(12.dp))

        Button(
            enabled = !loading,
            onClick = {

                val query = searchHandle.trim()

                if (query.isBlank()) {

                    searchMessage = "شناسه را وارد کنید"

                } else if (query == handle) {

                    searchMessage = "این شناسه متعلق به خودتان است"

                } else {

                    loading = true
                    searchMessage = "در حال جست‌وجو..."

                    Thread {

                        var error = ""
                        var userHandle = ""
                        var userName = ""

                        try {

                            val encoded = URLEncoder.encode(
                                query,
                                "UTF-8"
                            )

                            val result = apiRequest(
                                path = "/api/users/search?handle=$encoded",
                                token = token
                            )

                            val user = result.optJSONObject("user")
                                ?: result

                            userHandle = user.optString("handle")

                            userName = user.optString(
                                "name",
                                user.optString("display_name", userHandle)
                            )

                            if (userHandle.isBlank()) {
                                error = "کاربری با این شناسه پیدا نشد"
                            }

                        } catch (e: Exception) {

                            error = e.message ?: "خطا در جست‌وجو"
                        }

                        mainHandler.post {

                            loading = false

                            if (error.isBlank()) {

                                foundHandle = userHandle
                                foundName = userName
                                searchMessage = "کاربر پیدا شد"

                            } else {

                                foundHandle = ""
                                foundName = ""
                                searchMessage = error
                            }
                        }

                    }.start()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {

            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White
                )
            } else {
                Text("جست‌وجو")
            }
        }

        Spacer(Modifier.height(12.dp))

        if (searchMessage.isNotBlank()) {

            Text(
                searchMessage,
                color = NeonBlue
            )
        }

        if (foundHandle.isNotBlank()) {

            Spacer(Modifier.height(12.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = CardBackground
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onOpenChat(foundHandle)
                    }
            ) {

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {

                        Text(
                            foundName,
                            color = TextWhite,
                            fontSize = 17.sp
                        )

                        Text(
                            "@$foundHandle",
                            color = GrayText
                        )
                    }

                    Text(
                        "شروع گفتگو",
                        color = NeonBlue
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))

        Text(
            "گفتگوها",
            color = TextWhite,
            fontSize = 20.sp
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "برای شروع گفت‌وگو، شناسه کاربر موردنظر را جست‌وجو کنید.",
            color = GrayText,
            fontSize = 14.sp
        )
    }
}

@Composable
fun ChatScreen(
    token: String,
    myHandle: String,
    otherHandle: String,
    onBack: () -> Unit
) {

    val mainHandler = remember {
        Handler(Looper.getMainLooper())
    }

    var messages by remember {
        mutableStateOf(listOf<ChatMessage>())
    }

    var input by remember {
        mutableStateOf("")
    }

    var loading by remember {
        mutableStateOf(false)
    }

    var errorMessage by remember {
        mutableStateOf("")
    }

    fun loadMessages() {

        Thread {

            var newMessages = listOf<ChatMessage>()
            var error = ""

            try {

                val encoded = URLEncoder.encode(
                    otherHandle,
                    "UTF-8"
                )

                val result = apiRequest(
                    path = "/api/messages?with=$encoded&after=0",
                    token = token
                )

                val array = result.optJSONArray("messages")
                    ?: JSONArray()

                val list = mutableListOf<ChatMessage>()

                for (i in 0 until array.length()) {

                    val item = array.optJSONObject(i)
                        ?: continue

                    val from = item.optString(
                        "from",
                        item.optString(
                            "sender_handle",
                            item.optString("from_handle")
                        )
                    )

                    list.add(
                        ChatMessage(
                            id = item.optLong("id"),
                            from = from,
                            body = item.optString("body"),
                            createdAt = item.optString(
                                "created_at",
                                item.optString("createdAt")
                            )
                        )
                    )
                }

                newMessages = list

            } catch (e: Exception) {

                error = e.message ?: "خطا در دریافت پیام‌ها"
            }

            mainHandler.post {

                if (error.isBlank()) {
                    messages = newMessages
                    errorMessage = ""
                } else {
                    errorMessage = error
                }
            }

        }.start()
    }

    LaunchedEffect(otherHandle) {
        loadMessages()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardBackground)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text(
                    "بازگشت",
                    color = NeonBlue
                )
            }

            Column {

                Text(
                    otherHandle,
                    color = TextWhite,
                    fontSize = 18.sp
                )

                Text(
                    "گفتگوی خصوصی",
                    color = GrayText,
                    fontSize = 12.sp
                )
            }

            Spacer(Modifier.weight(1f))

            TextButton(
                onClick = {
                    loadMessages()
                }
            ) {
                Text(
                    "بروزرسانی",
                    color = NeonBlue
                )
            }
        }

        if (errorMessage.isNotBlank()) {

            Text(
                errorMessage,
                color = Color.Red,
                modifier = Modifier.padding(10.dp)
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {

            items(messages) { msg ->

                val mine = msg.from.equals(
                    myHandle,
                    ignoreCase = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (mine) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    }
                ) {

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) {
                                Color(0xFF123E68)
                            } else {
                                CardBackground
                            }
                        ),
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .padding(vertical = 4.dp)
                    ) {

                        Column(
                            modifier = Modifier.padding(12.dp)
                        ) {

                            Text(
                                msg.body,
                                color = TextWhite,
                                fontSize = 15.sp
                            )

                            if (msg.createdAt.isNotBlank()) {

                                Spacer(Modifier.height(5.dp))

                                Text(
                                    msg.createdAt,
                                    color = GrayText,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CardBackground)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                },
                placeholder = {
                    Text("پیام خود را بنویسید")
                },
                modifier = Modifier.weight(1f),
                maxLines = 4
            )

            Spacer(Modifier.width(8.dp))

            Button(
                enabled = !loading && input.isNotBlank(),

                onClick = {

                    val textToSend = input.trim()

                    if (textToSend.isNotBlank()) {

                        loading = true
                        input = ""

                        Thread {

                            var error = ""

                            try {

                                val body = JSONObject().apply {
                                    put("to", otherHandle)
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

                                loading = false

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
