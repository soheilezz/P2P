package com.example.p2p

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import java.net.HttpURLConnection
import java.net.URL

private const val SERVER_URL =
    "https://p2p-backend.qsd6rxkknrxgl7sq7wy02bfzc.workers.dev"

private val DarkBackground = Color(0xFF080D18)
private val NeonBlue = Color(0xFF168BFF)
private val TextWhite = Color(0xFFEAF2FF)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("p2p_profile", MODE_PRIVATE)

        setContent {
            MaterialTheme {
                var name by remember {
                    mutableStateOf(prefs.getString("name", "") ?: "")
                }

                var handle by remember {
                    mutableStateOf(prefs.getString("handle", "") ?: "")
                }

                var registered by remember {
                    mutableStateOf(name.isNotBlank() && handle.isNotBlank())
                }

                if (registered) {
                    HomeScreen(
                        name = name,
                        handle = handle,
                        onLogout = {
                            prefs.edit().clear().apply()
                            name = ""
                            handle = ""
                            registered = false
                        }
                    )
                } else {
                    RegisterScreen(
                        onRegister = { newName: String, newHandle: String ->
                            name = newName
                            handle = newHandle

                            prefs.edit()
                                .putString("name", newName)
                                .putString("handle", newHandle)
                                .apply()

                            registered = true
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun RegisterScreen(
    onRegister: (String, String) -> Unit
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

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

        Text("P2P", color = NeonBlue, fontSize = 42.sp)

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            "ساخت حساب کاربری",
            color = TextWhite,
            fontSize = 22.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("نام شما") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = handle,
            onValueChange = {
                handle = it.lowercase().replace("@", "")
            },
            label = { Text("شناسه کاربری") },
            placeholder = { Text("مثلاً soheil123") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = { Text("تکرار رمز عبور") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                val cleanHandle = handle.trim()

                when {
                    name.isBlank() ->
                        message = "نام خود را وارد کنید"

                    !cleanHandle.matches(Regex("[a-z0-9_]{3,24}")) ->
                        message = "شناسه باید ۳ تا ۲۴ حرف انگلیسی یا عدد باشد"

                    password.length < 10 ->
                        message = "رمز عبور باید حداقل ۱۰ کاراکتر باشد"

                    password != confirmPassword ->
                        message = "رمزهای عبور یکسان نیستند"

                    else -> {
                        loading = true
                        message = "در حال اتصال به سرور..."

                        val requestName = name.trim()
                        val requestPassword = password

                        Thread {
                            var success = false
                            var serverMessage = ""
                            var connection: HttpURLConnection? = null

                            try {
                                connection =
                                    URL("$SERVER_URL/api/register")
                                        .openConnection() as HttpURLConnection

                                connection.requestMethod = "POST"
                                connection.connectTimeout = 15000
                                connection.readTimeout = 15000
                                connection.doOutput = true

                                connection.setRequestProperty(
                                    "Content-Type",
                                    "application/json"
                                )

                                val json = JSONObject().apply {
                                    put("name", requestName)
                                    put("handle", cleanHandle)
                                    put("password", requestPassword)
                                }

                                connection.outputStream.use { output ->
                                    output.write(
                                        json.toString().toByteArray(Charsets.UTF_8)
                                    )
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

                                val responseJson =
                                    if (response.isNotBlank()) {
                                        JSONObject(response)
                                    } else {
                                        JSONObject()
                                    }

                                if (status in 200..299) {
                                    success = true
                                    serverMessage = "ثبت‌نام موفق بود"
                                } else {
                                    serverMessage = responseJson.optString("error", "ثبت‌نام انجام نشد") +
    if (responseJson.has("details")) {
        "\nجزئیات: " + responseJson.optString("details")
    } else {
        ""
    }
                                }

                            } catch (e: Exception) {
                                serverMessage =
                                    "خطای اتصال: ${e.message ?: "نامشخص"}"
                            } finally {
                                connection?.disconnect()
                            }

                            mainHandler.post {
                                loading = false
                                message = serverMessage

                                if (success) {
                                    onRegister(
                                        requestName,
                                        "@$cleanHandle"
                                    )
                                }
                            }
                        }.start()
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonBlue
            )
        ) {
            Text(
                if (loading) "لطفاً صبر کنید..." else "ثبت‌نام",
                fontSize = 17.sp
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = message,
            color = if (message == "ثبت‌نام موفق بود") {
                Color.Green
            } else {
                TextWhite
            }
        )
    }
}

@Composable
fun HomeScreen(
    name: String,
    handle: String,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "P2P",
            color = NeonBlue,
            fontSize = 42.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "سلام $name",
            color = TextWhite,
            fontSize = 24.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            handle,
            color = NeonBlue,
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            "حساب شما با موفقیت ثبت شده است.",
            color = TextWhite
        )

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonBlue
            )
        ) {
            Text("خروج از حساب")
        }
    }
}
