@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.p2p

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

val EMOJIS = listOf("👍", "❤️", "😂", "😮", "😢", "🔥")

suspend fun api(path: String, body: JSONObject? = null): JSONObject = withContext(Dispatchers.IO) {
    val reply = apiRequest(path, if (body == null) "GET" else "POST", sessionToken, body)
    if (!reply.optBoolean("ok", true)) error(reply.optString("error"))
    reply
}

private fun say(context: android.content.Context, text: String?) =
    android.widget.Toast.makeText(context, text ?: "انجام نشد", android.widget.Toast.LENGTH_SHORT).show()

suspend fun react(context: android.content.Context, kind: String, id: Long, emoji: String): JSONArray? =
    try { api("/api/react", JSONObject().put("kind", kind).put("id", id).put("emoji", emoji)).optJSONArray("reactions") }
    catch (e: Exception) { say(context, e.message); null }

@Composable
fun ReactionRow(items: JSONArray?, tap: (String) -> Unit) {
    if (items == null || items.length() == 0) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
        for (i in 0 until items.length()) {
            val r = items.getJSONObject(i)
            Text("${r.optString("e")} ${r.optInt("n")}", color = Color.White, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (r.optBoolean("mine")) Color(0xFF8B5CF6) else Color(0x44FFFFFF))
                    .clickable { tap(r.optString("e")) }.padding(horizontal = 8.dp, vertical = 3.dp))
        }
    }
}

@Composable
fun ReactionToggle(channelId: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(true) }
    LaunchedEffect(channelId) { runCatching { api("/api/reactions-setting?id=$channelId") }.onSuccess { on = !it.optBoolean("off") } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("واکنش ایموجی", color = Color.White, modifier = Modifier.weight(1f))
        Switch(on, { value -> scope.launch {
            try { api("/api/reactions-setting", JSONObject().put("id", channelId).put("off", !value)); on = value }
            catch (e: Exception) { say(context, e.message) }
        } })
    }
}

private fun clock(minutes: Int) = "%02d:%02d".format(minutes / 60, minutes % 60)

private fun pickTime(context: android.content.Context, current: Int, done: (Int) -> Unit) =
    android.app.TimePickerDialog(context, { _, h, m -> done(h * 60 + m) }, current / 60, current % 60, true).show()

/** Closing the chat, a daily quiet window, slow mode and timed mutes. Owner and admins only. */
@Composable
fun GroupModeration(id: Int, rules: JSONObject?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var closed by remember { mutableStateOf(rules?.optBoolean("closed") == true) }
    var from by remember { mutableIntStateOf(rules?.optInt("from", -1) ?: -1) }
    var to by remember { mutableIntStateOf(rules?.optInt("to", -1) ?: -1) }
    var slow by remember { mutableIntStateOf(rules?.optInt("slow") ?: 0) }
    var members by remember { mutableStateOf<JSONArray?>(null) }
    var muting by remember { mutableStateOf("") }
    fun run(block: suspend () -> Unit) { scope.launch { try { block() } catch (e: Exception) { say(context, e.message) } } }
    fun save() = run {
        val tz = java.util.TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000
        api("/api/groups/$id/rules", JSONObject().put("closed", closed).put("from", from).put("to", to).put("slow", slow).put("tz", tz))
        say(context, "ذخیره شد")
    }
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("بستن چت برای اعضا", Modifier.weight(1f))
        Switch(closed, { closed = it; save() })
    }
    Text("بستن خودکار هر روز", fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton({ pickTime(context, from.coerceAtLeast(0)) { from = it; if (to >= 0) save() } }) { Text("از " + if (from < 0) "—" else clock(from)) }
        TextButton({ pickTime(context, to.coerceAtLeast(0)) { to = it; if (from >= 0) save() } }) { Text("تا " + if (to < 0) "—" else clock(to)) }
        TextButton({ from = -1; to = -1; save() }) { Text("خاموش") }
    }
    Text("حالت آهسته (فاصله بین دو پیام هر عضو)", fontSize = 13.sp)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("خاموش" to 0, "۱۰ثانیه" to 10, "۳۰ثانیه" to 30, "۱دقیقه" to 60, "۵دقیقه" to 300).forEach { (label, s) ->
            FilterChip(slow == s, { slow = s; save() }, { Text(label) })
        }
    }
    TextButton({ run { members = api("/api/groups/$id/members").optJSONArray("members") } }) { Text("سکوت اعضا") }
    members?.let { list -> for (i in 0 until list.length()) {
        val m = list.getJSONObject(i)
        if (m.optString("role") != "owner") Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.optString("display_name"), Modifier.weight(1f))
            TextButton({ muting = m.optString("handle") }) { Text("سکوت") }
        }
    } }
    if (muting.isNotBlank()) AlertDialog(onDismissRequest = { muting = "" }, title = { Text("سکوت عضو") },
        text = { Column { listOf("۱۵ دقیقه" to 15, "۱ ساعت" to 60, "۸ ساعت" to 480, "۱ روز" to 1440, "رفع سکوت" to 0).forEach { (label, minutes) ->
            TextButton({ val handle = muting; muting = ""; run { api("/api/groups/$id/mute", JSONObject().put("handle", handle).put("minutes", minutes)); say(context, "انجام شد") } }) { Text(label) }
        } } }, confirmButton = {})
}
