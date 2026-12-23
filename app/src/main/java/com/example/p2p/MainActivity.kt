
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF080D17)
private val Panel = Color(0xFF172438)
private val Blue = Color(0xFF2196F3)

data class ChatMessage(
    val text: String,
    val mine: Boolean
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { P2PApp() }
    }
}

@Composable
fun P2PApp() {
    var myId by remember { mutableStateOf("P2P-1001") }
    var searchId by remember { mutableStateOf("") }
    var selectedUser by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val chats = remember {
        mutableStateMapOf<String, MutableList<ChatMessage>>()
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue)) {
        Column(
            Modifier.fillMaxSize().background(Bg).padding(18.dp)
        ) {
            if (selectedUser.isEmpty()) {

                Text(
                    "P2P",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = Blue
                )

                Text("شناسه من: $myId", color = Color.LightGray)

                Spacer(Modifier.height(25.dp))

                OutlinedTextField(
                    value = searchId,
                    onValueChange = {
                        searchId = it
                        error = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("شناسه کاربر را وارد کن") },
                    placeholder = { Text("مثلاً P2P-2002") },
                    singleLine = true,
                    trailingIcon = {
                        Icon(Icons.Default.Search, null)
                    }
                )

                Spacer(Modifier.height(10.dp))

                Button(
                    onClick = {
                        val id = searchId.trim()
                        if (id.isNotEmpty() && id != myId) {
                            selectedUser = id
                            chats.putIfAbsent(id, mutableListOf())
                            error = ""
                        } else {
                            error = "شناسه معتبر وارد کن"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text("جست‌وجو و شروع گفتگو")
                }

                if (error.isNotEmpty()) {
                    Text(error, color = Color.Red)
                }

                Spacer(Modifier.height(25.dp))

                Text(
                    "گفتگوهای من",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                if (chats.isEmpty()) {
                    Text(
                        "هنوز گفتگویی نداری. شناسه یک نفر را جست‌وجو کن.",
                        color = Color.Gray
                    )
                }

                LazyColumn {
                    items(chats.keys.toList()) { id ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp)
                                .clickable { selectedUser = id },
                            colors = CardDefaults.cardColors(
                                containerColor = Panel
                            )
                        ) {
                            Row(
                                Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    null,
                                    tint = Blue
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(id, color = Color.White)
                            }
                        }
                    }
                }

            } else {

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedUser = "" }) {
                        Icon(
                            Icons.Default.ArrowBack,
                            "Back",
                            tint = Color.White
                        )
                    }

                    Column {
                        Text(
                            selectedUser,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text("گفتگو", color = Color.Gray, fontSize = 12.sp)
                    }
                }

                HorizontalDivider(color = Panel)

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 15.dp)
                ) {
                    items(chats[selectedUser]?.toList() ?: emptyList()) { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (item.mine)
                                Arrangement.End else Arrangement.Start
                        ) {
                            Box(
                                Modifier.padding(vertical = 5.dp)
                                    .background(
                                        if (item.mine) Blue else Panel,
                                        RoundedCornerShape(15.dp)
                                    )
                                    .padding(12.dp)
                            ) {
                                Text(item.text, color = Color.White)
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("پیام بنویس...") },
                        singleLine = true
                    )

                    IconButton(
                        onClick = {
                            if (message.isNotBlank()) {
                                val list = chats[selectedUser]?.toMutableList()
                                    ?: mutableListOf()
                                list.add(ChatMessage(message.trim(), true))
                                chats[selectedUser] = list
                                message = ""
                            }
                        }
                    ) {
                        Icon(
                            Icons.Default.Send,
                            "Send",
                            tint = Blue
                        )
                    }
                }
            }
        }
    }
}
