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
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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

                val loggedIn = token.isNotBlank()

                if (!loggedIn) {
                    AuthScreen(
                        onAuthenticated = { newToken, newName, newHandle ->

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
            if (registerMode) "ساخت حساب کاربری"
            else "ورود به حساب کاربری",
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

                                resultName = user.optString("name")
                                resultHandle = user.optString("handle")

                                if (resultToken.isBlank()) {
                                    error = "سرور توکن ورود را ارسال نکرد"
                                }

                            } catch (e: Exception) {

                                error = e.message ?: "خطای نامشخص"

                            }

                            mainHandler.post {

                                loading = false

                                if (error.isBlank()) {

                                    message = "
