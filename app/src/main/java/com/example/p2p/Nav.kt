package com.example.p2p

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject

private val sections = listOf("چت‌ها" to Icons.Default.Forum, "گروه‌ها" to Icons.Default.Groups,
    "کانال‌ها" to Icons.Default.Campaign, "تلگرام" to Icons.Default.Send, "پروفایل" to Icons.Default.Person,
    "همه" to Icons.Default.Apps, "علاقه‌مندی" to Icons.Default.Star)
private val optional = listOf("همه", "علاقه‌مندی")
private var navVersion by mutableIntStateOf(0)
var navContext: android.content.Context? = null

private fun navPrefs() = navContext!!.getSharedPreferences("nav", 0)

private fun order(): List<String> {
    val saved = navPrefs().getString("order", "")!!.split(",").filter { name -> sections.any { it.first == name } }
    return saved + sections.map { it.first }.filter { it !in saved }
}

/** 3: the bottom bar, in the person's order; "همه" and favorites only when switched on. */
fun navTabs(): List<Pair<String, androidx.compose.ui.graphics.vector.ImageVector>> {
    navVersion
    return order().filter { it !in optional || navPrefs().getBoolean(it, false) }.map { name -> sections.first { it.first == name } }
}

@Composable
fun NavEditor() {
    var names by remember { mutableStateOf(order()) }
    var dragged by remember { mutableStateOf("") }
    val step = with(androidx.compose.ui.platform.LocalDensity.current) { 44.dp.toPx() }
    Text("ترتیب نوار پایین: انگشت را روی ☰ نگه دار و بالا یا پایین بکش")
    names.forEach { name -> key(name) {
        Row(Modifier.fillMaxWidth().height(44.dp).background(if (dragged == name) Accent.copy(alpha = 0.2f) else androidx.compose.ui.graphics.Color.Transparent),
            verticalAlignment = Alignment.CenterVertically) {
            Text("☰", Modifier.pointerInput(name) {
                var moved = 0f
                detectDragGesturesAfterLongPress(onDragStart = { dragged = name; moved = 0f },
                    onDragEnd = { dragged = "" }, onDragCancel = { dragged = "" }) { change, amount ->
                    change.consume()
                    moved += amount.y
                    val from = names.indexOf(name)
                    val to = (from + (moved / step).toInt()).coerceIn(0, names.lastIndex)
                    if (to != from) {
                        names = names.toMutableList().apply { add(to, removeAt(from)) }
                        moved -= (to - from) * step
                        navPrefs().edit().putString("order", names.joinToString(",")).apply()
                        navVersion++
                    }
                }
            }.padding(12.dp))
            Text(name, Modifier.weight(1f))
            if (name in optional) {
                var on by remember { mutableStateOf(navPrefs().getBoolean(name, false)) }
                Switch(on, { on = it; navPrefs().edit().putBoolean(name, it).apply(); navVersion++ })
            }
        }
    } }
}

/** Favorites are stored per account as "kind:id" to title. */
var openFavorite by mutableStateOf("")
private fun favoriteKey() = "fav_" + navContext!!.getSharedPreferences("p2p_profile", 0).getString("handle", "")
fun favorites(): List<Pair<String, String>> {
    navVersion
    val saved = JSONObject(navPrefs().getString(favoriteKey(), "{}")!!)
    return saved.keys().asSequence().map { it to saved.getString(it) }.toList()
}
fun isFavorite(key: String) = favorites().any { it.first == key }
fun toggleFavorite(key: String, title: String) {
    val saved = JSONObject(navPrefs().getString(favoriteKey(), "{}")!!)
    if (saved.has(key)) saved.remove(key) else saved.put(key, title)
    navPrefs().edit().putString(favoriteKey(), saved.toString()).apply()
    navVersion++
}
fun favoriteIcon(key: String) = when (key.substringBefore(':')) {
    "group" -> Icons.Default.Groups
    "channel" -> Icons.Default.Campaign
    else -> Icons.Default.Person
}
