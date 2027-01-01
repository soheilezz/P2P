package com.example.p2p

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import kotlin.concurrent.thread

/** Asks our own server for new messages; needs no Google service. */
class NotifyService : Service() {
    @Volatile private var running = false
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("watch", "اتصال پس‌زمینه", NotificationManager.IMPORTANCE_MIN))
        manager.createNotificationChannel(NotificationChannel("msg", "پیام‌ها", NotificationManager.IMPORTANCE_HIGH))
        startForeground(1, note("watch", "P2P", "منتظر پیام‌های جدید"))
        if (!running) {
            running = true
            thread {
                val seen = getSharedPreferences("seen", 0)
                var ticks = 0
                while (running) {
                    val token = getSharedPreferences("ui", 0).getString("ntoken", "") ?: ""
                    if (token.isBlank()) { stopSelf(); break }
                    if (!isQuiet(this@NotifyService)) runCatching {
                        val items = apiRequest("/api/notify", token = token).getJSONArray("items")
                        val edit = seen.edit()
                        for (i in 0 until items.length()) {
                            val item = items.getJSONObject(i)
                            val key = item.getString("key")
                            val count = item.getInt("n")
                            val muted = getSharedPreferences("mute", 0).getLong(key, 0L) > System.currentTimeMillis()
                            if (count > seen.getInt(key, 0) && !muted)
                                manager.notify(key.hashCode(), note(if (manager.getNotificationChannel("msg_$key") != null) "msg_$key" else "msg", item.getString("title"),
                                    item.optString("text").takeIf { it.isNotBlank() && getSharedPreferences("ui", 0).getBoolean("showText", false) }
                                        ?.let { if (it.contains("🔒1:")) "🔒 پیام رمزشده" else it }?.replace(Regex("""\[\[.*?]]"""), "📎") ?: "$count پیام خوانده‌نشده", key))
                            edit.putInt(key, count)
                        }
                        val present = (0 until items.length()).map { items.getJSONObject(it).getString("key") }.toSet()
                        seen.all.keys.filter { !it.startsWith("tg:") && it !in present }.forEach { edit.remove(it) }
                        edit.apply()
                    }
                    if (ticks++ % 10 == 0 && !isQuiet(this@NotifyService)) runCatching {
                        val channels = apiRequest("/api/telegram/channels", token = token).getJSONArray("channels")
                        for (i in 0 until channels.length()) runCatching {
                            val user = channels.getJSONObject(i).getString("channel_username").removePrefix("@")
                            val posts = apiRequest("/api/telegram/posts?username=$user", token = token).getJSONArray("posts")
                            val latest = (0 until posts.length()).maxOfOrNull { posts.getJSONObject(it).optString("url").substringAfterLast('/').toIntOrNull() ?: 0 } ?: 0
                            val before = seen.getInt("tg:$user", 0)
                            val muted = getSharedPreferences("mute", 0).getLong("tg:$user", 0L) > System.currentTimeMillis()
                            if (before > 0 && latest > before && !muted) manager.notify("tg:$user".hashCode(), note("msg", "@$user", "پست جدید در تلگرام"))
                            if (latest > 0) seen.edit().putInt("tg:$user", latest).apply()
                        }
                    }
                    try { Thread.sleep(60_000) } catch (_: InterruptedException) { break }
                }
            }
        }
        return START_STICKY
    }

    private fun note(channel: String, title: String, text: String, key: String = ""): Notification = Notification.Builder(this, channel)
        .setSmallIcon(android.R.drawable.sym_action_chat).setContentTitle(title).setContentText(text).setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .apply { if (key.startsWith("chat:")) {
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (android.os.Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val send = PendingIntent.getBroadcast(this@NotifyService, key.hashCode(), Intent(this@NotifyService, ReplyReceiver::class.java).putExtra("key", key), flags)
            addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "پاسخ", send)
                .addRemoteInput(android.app.RemoteInput.Builder("reply").setLabel("پیام…").build()).build())
        } }
        .build()

    override fun onDestroy() { running = false }
}

private fun isQuiet(c: Context): Boolean {
    val p = c.getSharedPreferences("ui", 0)
    if (!p.getBoolean("quiet", false)) return false
    val now = java.time.LocalTime.now().hour
    val from = p.getInt("quietFrom", 23); val to = p.getInt("quietTo", 7)
    return if (from <= to) now >= from && now < to else now >= from || now < to
}

@Composable
private fun QuietHours() {
    val p = LocalContext.current.getSharedPreferences("ui", 0)
    var on by remember { mutableStateOf(p.getBoolean("quiet", false)) }
    var from by remember { mutableIntStateOf(p.getInt("quietFrom", 23)) }
    var to by remember { mutableIntStateOf(p.getInt("quietTo", 7)) }
    var showText by remember { mutableStateOf(p.getBoolean("showText", false)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("نمایش متن پیام در اعلان", Modifier.weight(1f))
        Switch(showText, { showText = it; p.edit().putBoolean("showText", it).apply() })
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("ساعت سکوت", Modifier.weight(1f))
        Switch(on, { on = it; p.edit().putBoolean("quiet", it).apply() })
    }
    if (on) Row {
        TextButton(onClick = { from = (from + 1) % 24; p.edit().putInt("quietFrom", from).apply() }) { Text("از ساعت $from") }
        TextButton(onClick = { to = (to + 1) % 24; p.edit().putInt("quietTo", to).apply() }) { Text("تا ساعت $to") }
    }
}

class ReplyReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        val text = android.app.RemoteInput.getResultsFromIntent(intent)?.getCharSequence("reply")?.toString() ?: return
        val token = context.getSharedPreferences("ui", 0).getString("ntoken", "") ?: ""
        E2e.app = context.applicationContext
        val result = goAsync()
        Thread {
            val ok = runCatching { apiRequest("/api/messages", "POST", token, org.json.JSONObject().put("to", key.removePrefix("chat:")).put("body", text)) }.isSuccess
            val manager = context.getSystemService(android.app.NotificationManager::class.java)
            if (ok) manager.cancel(key.hashCode())
            else android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(context, "پاسخ ارسال نشد", android.widget.Toast.LENGTH_LONG).show() }
            result.finish()
        }.start()
    }
}

fun openChatSound(context: Context, handle: String) {
    val id = "msg_chat:$handle"
    context.getSystemService(android.app.NotificationManager::class.java)
        .createNotificationChannel(android.app.NotificationChannel(id, "گفتگو با $handle", android.app.NotificationManager.IMPORTANCE_HIGH))
    context.startActivity(Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, id))
}

/** 66: restart message checking after the phone boots. */
class BootReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) startNotify(context)
    }
}

fun startNotify(context: Context) {
    if (context.getSharedPreferences("ui", 0).getBoolean("notify", false))
        runCatching { context.startForegroundService(Intent(context, NotifyService::class.java)) }
}

@Composable
fun NotifySwitch() {
    val context = LocalContext.current
    var on by remember { mutableStateOf(context.getSharedPreferences("ui", 0).getBoolean("notify", false)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("اعلان پیام جدید (مصرف باتری بیشتر)", Modifier.weight(1f))
        Switch(on, {
            on = it
            context.getSharedPreferences("ui", 0).edit().putBoolean("notify", it).apply()
            if (it) {
                if (android.os.Build.VERSION.SDK_INT >= 33)
                    (context as? Activity)?.requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 7)
                startNotify(context)
            } else context.stopService(Intent(context, NotifyService::class.java))
        })
    }
    QuietHours()
}
