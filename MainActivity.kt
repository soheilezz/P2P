package com.example.p2p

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF0B1018)
private val Panel = Color(0xFF151E2B)
private val Accent = Color(0xFF5B9CFF)
private val Muted = Color(0xFF93A1B5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { P2PApp() }
    }
}

data class ChatPreview(val title: String, val message: String, val time: String, val initials: String)

@Composable
fun P2PApp() {
    var selectedTab by remember { mutableStateOf("گفتگوها") }
    var showInfo by remember { mutableStateOf(false) }
    val chats = listOf(
        ChatPreview("گفتگوی نمونه", "به P2P خوش آمدی", "اکنون", "P"),
        ChatPreview("دستگاه‌های نزدیک", "برای اتصال، جست‌وجو را آغاز کن", "—", "↔")
    )

    MaterialTheme(colorScheme = darkColorScheme(
        background = Bg, surface = Panel, primary = Accent,
        onBackground = Color(0xFFF4F7FB), onSurface = Color(0xFFF4F7FB)
    )) {
        Scaffold(
            containerColor = Bg,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showInfo = true },
                    containerColor = Accent,
                    contentColor = Color.White
                ) { Icon(Icons.Default.Add, contentDescription = "گفتگوی جدید") }
            },
            bottomBar = {
                NavigationBar(containerColor = Panel) {
                    NavigationBarItem(
                        selected = selectedTab == "گفتگوها",
                        onClick = { selectedTab = "گفتگوها" },
                        icon = { Icon(Icons.Default.Chat, null) },
                        label = { Text("گفتگوها") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == "اتصال",
                        onClick = { selectedTab = "اتصال" },
                        icon = { Icon(Icons.Default.NearMe, null) },
                        label = { Text("اتصال") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == "تنظیمات",
                        onClick = { selectedTab = "تنظیمات" },
                        icon = { Icon(Icons.Default.Settings, null) },
                        label = { Text("تنظیمات") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding)
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("P2P", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text("پیام‌رسان خصوصی", color = Muted, fontSize = 13.sp)
                    }
                    Box(
                        Modifier.background(Color(0xFF163629), CircleShape).padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text("● آماده", color = Color(0xFF70D6A0), fontSize = 12.sp) }
                }
                Spacer(Modifier.height(22.dp))

                if (selectedTab == "گفتگوها") {
                    Text("روش‌های ارتباط", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeCard("اینترنت", "ارتباط از راه دور", Icons.Default.Cloud, Modifier.weight(1f))
                        ModeCard("نزدیک", "بدون اینترنت", Icons.Default.NearMe, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("گفتگوهای اخیر", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(chats) { chat ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(18.dp))
                                    .clickable { showInfo = true }
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(46.dp).background(Color(0xFF263B59), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Text(chat.initials, color = Color.White, fontWeight = FontWeight.Bold) }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(chat.title, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(chat.message, color = Muted, fontSize = 12.sp)
                                }
                                Text(chat.time, color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    Text(selectedTab, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        when (selectedTab) {
                            "اتصال" -> "در نسخه بعدی، جست‌وجوی دستگاه‌های نزدیک و اتصال اینترنتی اضافه می‌شود."
                            else -> "تنظیمات حساب، اعلان‌ها و حریم خصوصی در نسخه‌های بعدی اضافه می‌شوند."
                        },
                        color = Muted, lineHeight = 24.sp
                    )
                }
            }
        }

        if (showInfo) {
            AlertDialog(
                onDismissRequest = { showInfo = false },
                containerColor = Panel,
                title = { Text("نسخه اولیه P2P") },
                text = { Text("این فایل فعلاً پیش‌نمایش رابط کاربری است. ارسال واقعی پیام، سرور اینترنتی و اتصال مستقیم هنوز پیاده‌سازی نشده‌اند.") },
                confirmButton = {
                    TextButton(onClick = { showInfo = false }) { Text("متوجه شدم") }
                }
            )
        }
    }
}

@Composable
fun ModeCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier.background(Panel, RoundedCornerShape(18.dp)).padding(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}
