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
                while (running) {
                    val token = getSharedPreferences("ui", 0).getString("ntoken", "") ?: ""
                    if (token.isBlank()) { stopSelf(); break }
                    runCatching {
                        val items = apiRequest("/api/notify", token = token).getJSONArray("items")
                        val edit = seen.edit()
                        for (i in 0 until items.length()) {
                            val item = items.getJSONObject(i)
                            val key = item.getString("key")
                            val count = item.getInt("n")
                            val muted = getSharedPreferences("mute", 0).getLong(key, 0L) > System.currentTimeMillis()
                            if (count > seen.getInt(key, 0) && !muted)
                                manager.notify(key.hashCode(), note("msg", item.getString("title"), "$count پیام خوانده‌نشده"))
                            edit.putInt(key, count)
                        }
                        edit.apply()
                    }
                    try { Thread.sleep(60_000) } catch (_: InterruptedException) { break }
                }
            }
        }
        return START_STICKY
    }

    private fun note(channel: String, title: String, text: String): Notification = Notification.Builder(this, channel)
        .setSmallIcon(android.R.drawable.sym_action_chat).setContentTitle(title).setContentText(text).setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        .build()

    override fun onDestroy() { running = false }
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
}
