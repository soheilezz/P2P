package com.example.p2p

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import org.json.JSONObject

private suspend fun photoRequest(token: String, path: String, body: JSONObject? = null): List<String>? = withContext(Dispatchers.IO) {
    runCatching {
        val list = apiRequest(path, if (body == null) "GET" else "POST", token, body).getJSONArray("photos")
        (0 until list.length()).map { list.getString(it) }
    }.getOrNull()
}

private suspend fun loadPhoto(id: String) = withContext(Dispatchers.IO) {
    runCatching { java.net.URL("$SERVER_URL/media/$id").openStream().use { android.graphics.BitmapFactory.decodeStream(it) } }.getOrNull()
}

/** 12: several profile photos; swipe between them. Only the owner gets add and delete. */
@Composable
fun ProfilePhotos(handle: String, editable: Boolean) {
    val clean = handle.filter { it.isLetterOrDigit() || it == '_' }
    val token = sessionToken
    var photos by remember(clean) { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun say(text: String) = android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
    LaunchedEffect(clean) { photoRequest(token, "/api/photos?handle=$clean")?.let { photos = it } }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                // Scaled down first, so a large camera photo still fits.
                val bytes = withContext(Dispatchers.IO) {
                    val size = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, size) }
                    val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = maxOf(1, maxOf(size.outWidth, size.outHeight) / 1280) }
                    var bitmap = context.contentResolver.openInputStream(uri)!!.use { android.graphics.BitmapFactory.decodeStream(it, null, options) }!!
                    val turn = context.contentResolver.openInputStream(uri)!!.use {
                        when (android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
                    }
                    if (turn != 0f) bitmap = android.graphics.Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, android.graphics.Matrix().apply { postRotate(turn) }, true)
                    java.io.ByteArrayOutputStream().also { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
                }
                val id = upload(token, bytes, "profile.jpg", "image/jpeg").substringAfter("[[media:").substringBefore('|')
                val updated = photoRequest(token, "/api/photos", JSONObject().put("add", id))
                if (updated == null) say("ذخیره نشد؛ حداکثر ۱۰ عکس") else photos = updated
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { say("ارسال عکس ناموفق بود") }
            busy = false
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (photos.isNotEmpty()) {
            val pager = rememberPagerState { photos.size }
            var full by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
            HorizontalPager(pager, Modifier.size(220.dp)) { page ->
                var picture by remember(photos[page]) { mutableStateOf<android.graphics.Bitmap?>(null) }
                LaunchedEffect(photos[page]) { picture = loadPhoto(photos[page]) }
                picture?.let { bitmap -> Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize().clickable { full = bitmap }, contentScale = ContentScale.Crop) }
            }
            Text("${pager.currentPage + 1} از ${photos.size}", fontSize = 12.sp)
            if (editable) TextButton(onClick = { scope.launch {
                val id = photos.getOrNull(pager.currentPage) ?: return@launch
                photoRequest(token, "/api/photos", JSONObject().put("remove", id))?.let { photos = it }
            } }) { Text("حذف این عکس", color = themed(0xFFFF7B93)) }
            full?.let { bitmap -> androidx.compose.ui.window.Dialog(onDismissRequest = { full = null }) {
                Image(bitmap.asImageBitmap(), null, Modifier.fillMaxWidth().clickable { full = null })
            } }
        }
        if (editable) TextButton(enabled = !busy, onClick = { pick.launch("image/*") }) { Text(if (busy) "در حال ارسال…" else "＋ افزودن عکس پروفایل", color = Accent) }
    }
}
