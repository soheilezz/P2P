package com.example.p2p

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.*
import org.json.JSONObject

private suspend fun request(path: String, token: String = "", body: JSONObject? = null): JSONObject? = withContext(Dispatchers.IO) {
    runCatching { apiRequest(path, if (body == null) "GET" else "POST", token, body) }.getOrNull()
}

private fun say(context: android.content.Context, text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()

/** 4, on the new device: show a code and wait for a signed-in device to approve it. */
@Composable
fun QrLogin(onLogin: (String, String, String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("ورود با QR", color = Accent) }
    if (!open) return
    var picture by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var status by remember { mutableStateOf("در حال ساخت کد…") }
    LaunchedEffect(Unit) {
        val made = request("/api/qr/new", body = JSONObject())
        val code = made?.optString("code") ?: run { status = "ارتباط برقرار نشد"; return@LaunchedEffect }
        picture = com.journeyapps.barcodescanner.BarcodeEncoder().encodeBitmap("p2plogin:$code", com.google.zxing.BarcodeFormat.QR_CODE, 600, 600)
        status = "در گوشی واردشده: تنظیمات ← اسکن ورود دستگاه دیگر"
        repeat(60) {
            delay(2000)
            val reply = request("/api/qr/poll?code=$code")
            if (reply != null && reply.optString("token").isNotBlank()) {
                onLogin(reply.getString("token"), reply.optString("name"), reply.optString("handle"))
                return@LaunchedEffect
            }
        }
        picture = null; status = "کد منقضی شد؛ دوباره باز کن"
    }
    AlertDialog(onDismissRequest = { open = false }, title = { Text("ورود با QR") },
        text = { Column { picture?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth()) }; Text(status) } },
        confirmButton = { TextButton(onClick = { open = false }) { Text("بستن") } })
}

/** 4, on the signed-in device. */
@Composable
fun QrApprove(token: String) {
    var code by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val scan = androidx.activity.compose.rememberLauncherForActivityResult(ScanContract()) { result ->
        result.contents?.takeIf { it.startsWith("p2plogin:") }?.let { code = it.removePrefix("p2plogin:") }
    }
    TextButton(onClick = { scan.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setBeepEnabled(false).setPrompt("کد QR دستگاه دیگر را اسکن کن")) }) {
        Text("📷 اسکن ورود دستگاه دیگر")
    }
    if (code.isNotBlank()) AlertDialog(onDismissRequest = { code = "" }, title = { Text("ورود دستگاه دیگر؟") },
        text = { Text("آن دستگاه به کل حسابت دسترسی پیدا می‌کند. فقط وقتی تأیید کن که گوشی خودت است و کد را کسی برایت نفرستاده.") },
        confirmButton = { TextButton(onClick = {
            val approved = code; code = ""
            scope.launch { say(context, if (request("/api/qr/approve", token, JSONObject().put("code", approved)) != null) "وارد شد" else "کد منقضی یا نامعتبر است") }
        }) { Text("تأیید") } },
        dismissButton = { TextButton(onClick = { code = "" }) { Text("انصراف") } })
}

/** 35: a topic is a "#name " prefix; picking one filters the group and prefixes new messages. */
@Composable
fun TopicBar(bodies: List<String>, selected: String, onSelect: (String) -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    val topics = (bodies.mapNotNull { Regex("""^#([^\s#]{1,30}) """).find(it)?.groupValues?.get(1) } + selected).filter { it.isNotEmpty() }.distinct()
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        (listOf("") + topics).forEach { topic ->
            FilterChip(selected == topic, { onSelect(topic) }, { Text(if (topic.isEmpty()) "همه" else "#$topic", fontSize = 12.sp) }, Modifier.padding(horizontal = 3.dp))
        }
        TextButton(onClick = { adding = true }) { Text("＋ تاپیک", color = Accent, fontSize = 12.sp) }
    }
    if (adding) AlertDialog(onDismissRequest = { adding = false }, title = { Text("تاپیک تازه") },
        text = { OutlinedTextField(name, { name = it.filter { c -> !c.isWhitespace() && c != '#' }.take(30) }) },
        confirmButton = { TextButton(onClick = { if (name.isNotEmpty()) onSelect(name); adding = false; name = "" }) { Text("ساخت") } })
}

/** 55: draw on a photo, or crop it to the dragged rectangle. */
@Composable
fun ImageEditor(bytes: ByteArray, onClose: () -> Unit, onDone: (ByteArray) -> Unit) {
    var bitmap by remember {
        mutableStateOf(android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size).copy(android.graphics.Bitmap.Config.ARGB_8888, true))
    }
    var version by remember { mutableIntStateOf(0) }
    var crop by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(Offset.Zero) }
    var end by remember { mutableStateOf(Offset.Zero) }
    var scaleNow by remember { mutableFloatStateOf(1f) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose) {
        Surface { Column(Modifier.padding(8.dp)) {
            val shown = remember(bitmap, version) { bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false).asImageBitmap() }
            androidx.compose.foundation.layout.BoxWithConstraints {
                val ratio = bitmap.width.toFloat() / bitmap.height
                val width = minOf(maxWidth, 420.dp * ratio)
                Image(shown, null, Modifier.width(width).aspectRatio(ratio).pointerInput(crop, bitmap) {
                    val scale = bitmap.width.toFloat() / size.width
                    scaleNow = scale
                    detectDragGestures(onDragStart = { start = it; end = it }) { change, amount ->
                        change.consume(); end = change.position
                        if (!crop) {
                            val paint = android.graphics.Paint().apply { color = android.graphics.Color.RED; strokeWidth = 6 * scale; strokeCap = android.graphics.Paint.Cap.ROUND }
                            val from = change.position - amount
                            android.graphics.Canvas(bitmap).drawLine(from.x * scale, from.y * scale, change.position.x * scale, change.position.y * scale, paint)
                            version++
                        }
                    }
                }.cropFrame(crop, start, end))
            }
            Row {
                TextButton(onClick = { crop = !crop; start = Offset.Zero; end = Offset.Zero }) { Text(if (crop) "✏️ نقاشی" else "✂️ برش") }
                if (crop) TextButton(onClick = {
                    // The drag was measured on the scaled picture.
                    val scale = scaleNow
                    val left = (minOf(start.x, end.x) * scale).toInt().coerceIn(0, bitmap.width - 1)
                    val top = (minOf(start.y, end.y) * scale).toInt().coerceIn(0, bitmap.height - 1)
                    val w = (kotlin.math.abs(end.x - start.x) * scale).toInt().coerceAtMost(bitmap.width - left)
                    val h = (kotlin.math.abs(end.y - start.y) * scale).toInt().coerceAtMost(bitmap.height - top)
                    if (w > 20 && h > 20) { bitmap = android.graphics.Bitmap.createBitmap(bitmap, left, top, w, h).copy(android.graphics.Bitmap.Config.ARGB_8888, true); crop = false }
                }) { Text("اعمال برش") }
                TextButton(onClick = onClose) { Text("انصراف") }
                TextButton(onClick = {
                    onDone(java.io.ByteArrayOutputStream().also { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray())
                }) { Text("تمام") }
            }
        } }
    }
}

private fun Modifier.cropFrame(show: Boolean, start: Offset, end: Offset) = drawWithContent {
    drawContent()
    if (show) drawRect(Color.Yellow, Offset(minOf(start.x, end.x), minOf(start.y, end.y)),
        androidx.compose.ui.geometry.Size(kotlin.math.abs(start.x - end.x), kotlin.math.abs(start.y - end.y)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
}

/** 56: re-encode a video at 720p before sending. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
suspend fun compressVideo(context: android.content.Context, bytes: ByteArray): ByteArray? = withContext(Dispatchers.Main) {
    val input = java.io.File(context.cacheDir, "compress-in.mp4")
    val output = java.io.File(context.cacheDir, "compress-out.mp4")
    withContext(Dispatchers.IO) { input.writeBytes(bytes); output.delete() }
    val done = CompletableDeferred<Boolean>()
    val transformer = androidx.media3.transformer.Transformer.Builder(context)
        .setVideoMimeType(androidx.media3.common.MimeTypes.VIDEO_H264)
        .addListener(object : androidx.media3.transformer.Transformer.Listener {
            override fun onCompleted(composition: androidx.media3.transformer.Composition, result: androidx.media3.transformer.ExportResult) { done.complete(true) }
            override fun onError(composition: androidx.media3.transformer.Composition, result: androidx.media3.transformer.ExportResult, exception: androidx.media3.transformer.ExportException) { done.complete(false) }
        }).build()
    val item = androidx.media3.transformer.EditedMediaItem.Builder(androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(input)))
        .setEffects(androidx.media3.transformer.Effects(emptyList(), listOf(androidx.media3.effect.Presentation.createForHeight(720)))).build()
    try {
        transformer.start(item, output.path)
        if (done.await()) withContext(Dispatchers.IO) { output.readBytes() } else null
    } finally {
        if (!done.isCompleted) transformer.cancel()
        input.delete(); output.delete()
    }
}
