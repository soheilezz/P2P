package com.example.p2p

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { P2PApp() }
    }
}

@Composable
fun P2PApp() {
    var message by remember { mutableStateOf("") }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF2196F3),
            background = Color(0xFF080D17),
            surface = Color(0xFF151E2B)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF080D17))
                .padding(20.dp)
        ) {
            Text(
                "P2P",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2196F3)
            )

            Text(
                "پیام‌رسان خصوصی شما",
                color = Color.LightGray
            )

            Spacer(Modifier.height(30.dp))

            Text(
                "سلام! به پیام‌رسان P2P خوش آمدید 👋",
                color = Color.White,
                fontSize = 18.sp
            )

            Spacer(Modifier.height(25.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF172438)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("ارتباط اینترنتی", color = Color.White)
                    Text("ارسال پیام از راه دور", color = Color.LightGray)
                }
            }

            Spacer(Modifier.height(15.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF172438)
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    Text("اتصال مستقیم گوشی", color = Color.White)
                    Text("ارتباط نزدیک بدون اینترنت", color = Color.LightGray)
                }
            }

            Spacer(Modifier.height(25.dp))

            Text("گفتگوها", color = Color.White, fontSize = 20.sp)

            Spacer(Modifier.height(15.dp))

            Text("هنوز گفتگویی شروع نشده است.", color = Color.Gray)

            Spacer(Modifier.weight(1f))

            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("پیام خود را بنویسید...") },
                trailingIcon = {
                    IconButton(onClick = { message = "" }) {
                        Icon(Icons.Default.Send, "Send")
                    }
                },
                singleLine = true
            )
        }
    }
}
