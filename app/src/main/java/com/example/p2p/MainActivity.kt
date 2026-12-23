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
import androidx.compose.ui.platform.LocalContext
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
                        onRegister = { newName, newHandle ->
                            name = newName
                            handle = newHandle

                            prefs.edit()
                                .putString("name", newName)
                                .putString("handle", newHandle)
                                .apply()

                            registered = true
                       
