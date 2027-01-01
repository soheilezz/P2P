package com.example.p2p

import android.util.Base64
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.sp
import java.security.*
import java.security.spec.*
import javax.crypto.*
import javax.crypto.spec.*
import kotlinx.coroutines.*
import org.json.JSONObject

/** 6: optional end-to-end encryption of private text messages (ECDH P-256 + AES-GCM). */
object E2e {
    lateinit var app: android.content.Context
    private const val TAG = "🔒1:"

    private val prefs get() = app.getSharedPreferences("e2e", 0)
    private val me get() = (app.getSharedPreferences("p2p_profile", 0).getString("handle", "") ?: "").removePrefix("@").lowercase()
    private fun id(peer: String) = me + "|" + peer.removePrefix("@").lowercase()
    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun unb64(text: String) = Base64.decode(text, Base64.NO_WRAP)
    // Kept outside backups: the private key never leaves this phone.
    private fun keyFile() = java.io.File(app.noBackupFilesDir, "e2e_$me")
    private fun mine(): List<String>? = keyFile().takeIf { it.exists() }?.readLines()

    fun enabled(peer: String) = prefs.getBoolean("on:" + id(peer), false)
    private fun peerKey(peer: String) = prefs.getString("key:" + id(peer), null)

    private fun serverKey(handle: String, token: String) =
        apiRequest("/api/keys?handle=" + java.net.URLEncoder.encode(handle.removePrefix("@"), "UTF-8"), token = token).optString("key")

    /** Publishes this phone's public key, unless another device of the account already owns one. */
    fun publish(token: String, replace: Boolean = false) {
        if (me.isEmpty() || token.isBlank()) return
        val published = serverKey(me, token)
        var local = mine()
        if (local == null && (published.isEmpty() || replace)) {
            val pair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
            local = listOf(b64(pair.private.encoded), b64(pair.public.encoded))
            keyFile().writeText(local.joinToString("\n"))
        }
        if (local != null && (published.isEmpty() || replace)) apiRequest("/api/keys", "POST", token, JSONObject().put("key", local[1]))
    }

    fun ready(token: String) = mine()?.get(1)?.let { it == serverKey(me, token) } == true

    /** Remembers the peer's key the first time; later changes need the person's approval. */
    fun learn(peer: String, token: String, replace: Boolean = false) {
        if (peerKey(peer) != null && !replace) return
        val key = serverKey(peer, token)
        if (key.isNotEmpty()) prefs.edit().putString("key:" + id(peer), key).apply()
    }

    private fun secret(peer: String): SecretKeySpec? {
        val local = mine() ?: return null
        val other = peerKey(peer) ?: return null
        val factory = KeyFactory.getInstance("EC")
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(factory.generatePrivate(PKCS8EncodedKeySpec(unb64(local[0]))))
        agreement.doPhase(factory.generatePublic(X509EncodedKeySpec(unb64(other))), true)
        val names = listOf(me, peer.removePrefix("@").lowercase()).sorted().joinToString("|")
        return SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(agreement.generateSecret() + names.toByteArray()), "AES")
    }

    /** Same digits on both phones means nobody swapped the keys on the way. */
    fun safetyCode(peer: String): String {
        val a = mine()?.get(1) ?: return ""
        val b = peerKey(peer) ?: return ""
        return MessageDigest.getInstance("SHA-256").digest(listOf(a, b).sorted().joinToString("").toByteArray())
            .take(8).joinToString(" ") { "%02x".format(it) }
    }

    /** Called for every request: encrypts the text, or fails. It never falls back to plain text. */
    fun outgoing(path: String, body: JSONObject?, peer: String = body?.optString("to") ?: ""): JSONObject? {
        if (body == null || !::app.isInitialized || peer.isBlank() || !body.has("body")) return body
        if (!(path.startsWith("/api/messages") || path == "/api/schedule") || !enabled(peer)) return body
        var text = body.getString("body")
        if (text.startsWith("[[media:") || text.contains(TAG)) return body
        val silent = if (text.startsWith("🔕 ")) "🔕 " else ""
        text = text.removePrefix(silent)
        val key = secret(peer) ?: throw Exception("کلید رمزنگاری آماده نیست؛ پیام ارسال نشد")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
        val sealed = silent + TAG + b64(cipher.iv + cipher.doFinal(text.toByteArray()))
        if (sealed.length > 4000) throw Exception("برای پیام رمزشده متن خیلی بلند است")
        return JSONObject(body.toString()).put("body", sealed)
    }

    fun incoming(peer: String, text: String): String {
        val at = text.indexOf(TAG)
        if (at < 0) return text
        return runCatching {
            val data = unb64(text.substring(at + TAG.length))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secret(peer)!!, GCMParameterSpec(128, data, 0, 12))
            val plain = String(cipher.doFinal(data, 12, data.size - 12))
            // The other side encrypts, so replies are encrypted too unless turned off here.
            if (!prefs.contains("on:" + id(peer))) prefs.edit().putBoolean("on:" + id(peer), true).apply()
            text.substring(0, at) + plain
        }.getOrElse { "🔒 پیام رمزشده (روی این گوشی قابل خواندن نیست)" }
    }

    fun set(peer: String, on: Boolean) = prefs.edit().putBoolean("on:" + id(peer), on).apply()
}

@Composable
fun E2eButton(token: String, peer: String) {
    var open by remember { mutableStateOf(false) }
    var on by remember(peer) { mutableStateOf(E2e.enabled(peer)) }
    var ready by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var version by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open, version) {
        on = E2e.enabled(peer)
        if (open) withContext(Dispatchers.IO) { runCatching { E2e.publish(token); E2e.learn(peer, token); ready = E2e.ready(token); code = E2e.safetyCode(peer) } }
    }
    TextButton(onClick = { open = true }) { Text(if (on) "🔒 رمز روشن" else "🔓 رمزنگاری", color = Accent, fontSize = 12.sp) }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text("رمزنگاری سرتاسری") },
        text = { Column {
            Text("فقط متن پیام‌ها رمز می‌شود؛ عکس، ویس، فایل و توضیح آن‌ها نه. با پاک کردن برنامه، پیام‌های قبلی خوانده نمی‌شوند.")
            if (!ready) {
                Text("کلید این حساب روی این گوشی نیست.")
                TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { runCatching { E2e.publish(token, true) } }; version++ } }) { Text("ساخت کلید برای همین گوشی") }
            } else if (code.isEmpty()) Text("طرف مقابل هنوز نسخه‌ی جدید را باز نکرده است.")
            else {
                Text("کد امنیتی (باید در هر دو گوشی یکی باشد):\n$code")
                TextButton(onClick = { scope.launch { withContext(Dispatchers.IO) { runCatching { E2e.learn(peer, token, true) } }; version++ } }) { Text("دریافت دوباره کلید طرف مقابل") }
            }
        } },
        confirmButton = { TextButton(enabled = on || (ready && code.isNotEmpty()), onClick = { E2e.set(peer, !on); on = !on; open = false }) { Text(if (on) "خاموش کن" else "روشن کن") } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}
