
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

data class ChatMessage(val text: String, val mine: Boolean)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { P2PApp() }
    }
}

@Composable
fun P2PApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("P2P_PROFILE", 0)
    }

    var myName by remember {
        mutableStateOf(prefs.getString("name", "") ?: "")
    }
    var myId by remember {
        mutableStateOf(prefs.getString("id", "") ?: "")
    }

    var nameInput by remember { mutableStateOf(myName) }
    var idInput by remember { mutableStateOf(myId) }
    var showProfile by remember { mutableStateOf(myId.isBlank()) }

    var searchId by remember { mutableStateOf("") }
    var selectedUser by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    val chats = remember {
        mutableStateMapOf<String, List<ChatMessage>>()
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue)) {
        Column(
            Modifier.fillMaxSize()
                .background(Bg)
                .padding(18.dp)
        ) {
            if (selectedUser.isEmpty()) {

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "P2P",
                            color = Blue,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "پیام‌رسان خصوصی",
                            color = Color.LightGray
                        )
                    }

                    IconButton(onClick = {
                        nameInput = myName
                        idInput = myId
                        showProfile = true
                    }) {
                        Icon(
                            Icons.Default.AccountCircle,
                            "Profile",
                            tint = Blue,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Panel
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("پروفایل من", color = Color.White)
                        Text(
                            myName.ifBlank { "نام خود را تنظیم کن" },
                            color = Color.LightGray
                        )
                        Text(
                            "ID: ${myId.ifBlank { "تنظیم نشده" }}",
                            color = Blue
                        )
                        TextButton(onClick = {
                            nameInput = myName
                            idInput = myId
                            showProfile = true
                        }) {
                            Text("ویرایش پروفایل")
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Text(
                    "پیدا کردن دوستان",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = searchId,
                    onValueChange = {
                        searchId = it
                        error = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("شناسه دوستت را وارد کن") },
                    placeholder = { Text("مثلاً ALI-2026") },
                    singleLine = true,
                    trailingIcon = {
                        Icon(Icons.Default.Search, null)
                    }
                )

                Button(
                    onClick = {
                        val target = searchId.trim()
                        when {
                            target.isBlank() ->
                                error = "شناسه را وارد کن"

                            target.equals(myId, true) ->
                                error = "این شناسه متعلق به خودت است"

                            else -> {
                                chats.putIfAbsent(target, emptyList())
                                selectedUser = target
                                error = ""
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Icon(Icons.Default.Search, null)
                    Spacer(Modifier.width(8.dp))
                    Text("جست‌وجو و شروع چت")
                }

                if (error.isNotEmpty()) {
                    Text(error, color = Color.Red)
                }

                Spacer(Modifier.height(25.dp))

                Text(
                    "گفتگوهای من",
                    color = Color.White,
                    fontSize = 20.sp
                )

                LazyColumn {
                    items(chats.keys.toList()) { id ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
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
                    IconButton(onClick = {
                        selectedUser = ""
                    }) {
                        Icon(
                            Icons.Default.ArrowBack,
                            null,
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(selectedUser, color = Color.White)
                        Text("شناسه مخاطب", color = Color.Gray)
                    }
                }

                HorizontalDivider(color = Panel)

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    items(chats[selectedUser] ?: emptyList()) { item ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                if (item.mine) Arrangement.End
                                else Arrangement.Start
                        ) {
                            Box(
                                Modifier.padding(5.dp)
                                    .background(
                                        if (item.mine) Blue else Panel,
                                        RoundedCornerShape(14.dp)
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
                        placeholder = { Text("پیام بنویس...") }
                    )

                    IconButton(onClick = {
                        if (message.isNotBlank()) {
                            chats[selectedUser] =
                                (chats[selectedUser] ?: emptyList()) +
                                ChatMessage(message.trim(), true)
                            message = ""
                        }
                    }) {
                        Icon(
                            Icons.Default.Send,
                            null,
                            tint = Blue
                        )
                    }
                }
            }
        }

        if (showProfile) {
            AlertDialog(
                onDismissRequest = {
                    showProfile = false
                },
                containerColor = Panel,
                title = {
                    Text("ساخت پروفایل P2P")
                },
                text = {
                    Column {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("نام شما") },
                            singleLine = true
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = idInput,
                            onValueChange = { idInput = it },
                            label = { Text("شناسه اختصاصی شما") },
                            placeholder = { Text("مثلاً ALI-2026") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (nameInput.isNotBlank() &&
                            idInput.isNotBlank() &&
                            !idInput.contains(" ")
                        ) {
                            myName = nameInput.trim()
                            myId = idInput.trim()
                            prefs.edit()
                                .putString("name", myName)
                                .putString("id", myId)
                                .apply()
                            showProfile = false
                        }
                    }) {
                        Text("ذخیره پروفایل")
                    }
                }
            )
        }
    }
}
