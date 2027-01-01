@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.example.p2p

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import kotlin.math.*

private val Purple: Color get() = themed(0xFF8B5CF6)
private val Soft: Color get() = themed(0xFFA78BFA)
private val Panel: Color get() = themed(0xFF12102B)
private val Chip: Color get() = themed(0xFF1A1638)
private val Night: Color get() = themed(0xFF07071A)

private val tabs get() = navTabs()

@Composable
fun Logo(width: Dp = 120.dp) = Image(androidx.compose.ui.res.painterResource(R.drawable.p2p_logo), "P2P", Modifier.width(width), contentScale = androidx.compose.ui.layout.ContentScale.FillWidth)

@Composable
fun NotchBar(tab: String, onLogout: () -> Unit, onTab: (String) -> Unit) {
    var settings by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun hold(index: Int): Int { if (pref(context, "haptic")) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); return index }
    var wheel by remember { mutableStateOf<Int?>(null) }
    val selected = tabs.indexOfFirst { it.first == tab }.coerceAtLeast(0)
    val goal = (tabs.lastIndex - selected).toFloat()
    val drop = pref(context, "drop")
    val position by animateFloatAsState(goal, spring(0.65f, if (drop) 320f else 900f), label = "head")
    val tail by animateFloatAsState(goal, spring(0.9f, if (drop) 90f else 900f), label = "tail")
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(92.dp)) {
            val cell = maxWidth / tabs.size
            Canvas(Modifier.fillMaxSize()) {
                val x = cell.toPx() * (position + .5f); val top = 24.dp.toPx(); val d = 1.dp.toPx()
                drawPath(Path().apply {
                    moveTo(0f, top); lineTo(x - 48 * d, top)
                    cubicTo(x - 26 * d, top, x - 34 * d, top + 38 * d, x, top + 38 * d)
                    cubicTo(x + 34 * d, top + 38 * d, x + 26 * d, top, x + 48 * d, top)
                    lineTo(size.width, top); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }, Chip)
                // water drop: a slower tail joined to the head by a thinning neck
                val cy = 26.dp.toPx(); val tx = cell.toPx() * (tail + .5f); val gap = abs(x - tx)
                if (gap > d) {
                    val r = 24 * d; val small = (r - gap / 12).coerceAtLeast(7 * d); val mid = (x + tx) / 2
                    val waist = (small - gap / 14).coerceAtLeast(3 * d)
                    drawCircle(Purple, small, Offset(tx, cy))
                    drawPath(Path().apply {
                        moveTo(tx, cy - small); quadraticBezierTo(mid, cy - waist, x, cy - r)
                        lineTo(x, cy + r); quadraticBezierTo(mid, cy + waist, tx, cy + small); close()
                    }, Purple)
                }
            }
            tabs.asReversed().forEachIndexed { i, (label, icon) ->
                Column(Modifier.offset(x = cell * i, y = 34.dp).width(cell).height(56.dp).combinedClickable(onClick = { onTab(label) }, onLongClick = { wheel = hold(tabs.lastIndex - i) }),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    if (label == tab) Text(label, color = Soft, fontSize = 11.sp, modifier = Modifier.padding(top = 22.dp))
                    else Icon(icon, label, tint = themed(0xFF9D97C4))
                }
            }
            Box(Modifier.offset(x = cell * (position + .5f) - 26.dp).size(52.dp).clip(CircleShape).background(Purple)
                .combinedClickable(onClick = {}, onLongClick = { wheel = hold(selected) }), contentAlignment = Alignment.Center) {
                Icon(tabs[selected].second, tab, tint = Color.White)
            }
        }
    }
    wheel?.let { held -> Wheel(held, { wheel = null }) { if (it == "تنظیمات") settings = true else onTab(it); wheel = null } }
    if (settings) SettingsSheet({ settings = false }, onLogout)
}

@Composable
private fun Wheel(start: Int, close: () -> Unit, pick: (String) -> Unit) {
    var at by remember { mutableFloatStateOf(start.toFloat()) }
    val shown = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(280, easing = FastOutSlowInEasing)) }
    val entries = tabs + ("تنظیمات" to Icons.Default.Settings)
    val stars = favorites()
    var starAt by remember { mutableFloatStateOf(((stars.size - 1) / 2f).coerceAtLeast(0f)) }
    var left by remember { mutableStateOf(false) }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxSize().background(Night).clickable { close() }
                .pointerInput(stars.size) {
                    detectVerticalDragGestures(onDragStart = { left = stars.isNotEmpty() && it.x < size.width / 2 },
                        onDragEnd = { at = at.roundToInt().toFloat(); starAt = starAt.roundToInt().toFloat() }) { _, dy ->
                        if (left) starAt = (starAt - dy / 220f).coerceIn(0f, stars.lastIndex.toFloat())
                        else at = (at - dy / 220f).coerceIn(0f, entries.lastIndex.toFloat())
                    }
                }) {
                Box(Modifier.align(Alignment.TopStart).padding(24.dp).alpha(shown.value)) { Logo(130.dp) }
                stars.forEachIndexed { i, (key, title) ->
                    val d = i - starAt; val on = abs(d) < .5f
                    val slide = ((1f - shown.value) * (120 + 40 * abs(d))).dp
                    Row(Modifier.offset(x = 14.dp - (7 * d * d).dp - slide, y = maxHeight / 2 + (84 * d).dp - 26.dp)
                        .width(170.dp).graphicsLayerCompat(d * 5, 1f - min(abs(d) * .2f, .7f)).clickable { openFavorite = key; close() },
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(66.dp, 50.dp).background(if (on) Purple else Chip, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(favoriteIcon(key), title, tint = if (on) Color.White else Soft)
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(title, color = themed(0xFFF1EEFF), fontSize = if (on) 16.sp else 14.sp, maxLines = 1)
                    }
                }
                entries.forEachIndexed { i, (label, icon) ->
                    val slide = ((1f - shown.value) * (120 + 40 * abs(i - at))).dp
                    val d = i - at; val on = abs(d) < .5f
                    Row(Modifier.offset(x = maxWidth - 280.dp + (7 * d * d).dp + slide, y = maxHeight / 2 + (84 * d).dp - 26.dp)
                        .width(220.dp).graphicsLayerCompat(-d * 5, 1f - min(abs(d) * .2f, .7f)).clickable { pick(label) },
                        horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Color.White, fontSize = if (on) 18.sp else 15.sp)
                        Spacer(Modifier.width(14.dp))
                        Box(Modifier.size(66.dp, 50.dp).background(if (on) Purple else Chip, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(icon, label, tint = if (on) Color.White else Soft)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.graphicsLayerCompat(angle: Float, fade: Float) = this.rotate(angle).alpha(fade)

@Composable
fun AttachSheet(close: () -> Unit, pick: (String) -> Unit) = ModalBottomSheet(close, containerColor = Panel) {
    Row(Modifier.fillMaxWidth().padding(bottom = 28.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        Tile(Icons.Default.Image, "گالری", Purple) { pick("image/*") }
        Tile(Icons.Default.Videocam, "ویدیو", themed(0xFFD9468F)) { pick("video/*") }
        Tile(Icons.Default.Description, "فایل", themed(0xFF3B82F6)) { pick("*/*") }
        Tile(Icons.Default.MusicNote, "موسیقی", themed(0xFFE08A3C)) { pick("audio/*") }
    }
    attachExtras(close)
}

@Composable
private fun Tile(icon: ImageVector, label: String, color: Color, click: () -> Unit) =
    Column(Modifier.clickable(onClick = click), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(58.dp).background(color, CircleShape), contentAlignment = Alignment.Center) { Icon(icon, label, tint = Color.White) }
        Text(label, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }

@Composable
fun RecordingBubble(levels: List<Float>, seconds: Int, cancelling: Boolean) {
    val above = with(androidx.compose.ui.platform.LocalDensity.current) { 80.dp.roundToPx() }
    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -above)) {
        Column(Modifier.background(if (cancelling) themed(0xFF2A1022) else Chip, RoundedCornerShape(24.dp)).padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.height(32.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                levels.forEach { Box(Modifier.size(3.dp, (4 + 28 * it).dp).background(Soft, CircleShape)) }
            }
            Text(if (cancelling) "رها کنید تا لغو بشه" else "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}  •  برای لغو بکشید", color = Color.White, fontSize = 12.sp)
        }
    }
}

@Composable
fun MessageSheet(
    close: () -> Unit, reply: (() -> Unit)?, copy: (() -> Unit)?, forward: (() -> Unit)?, edit: (() -> Unit)?,
    save: @Composable () -> Unit, deleteMine: () -> Unit, deleteAll: (() -> Unit)?,
    react: ((String) -> Unit)? = null,
    pinIt: (() -> Unit)? = null,
) = ModalBottomSheet(close, containerColor = Panel) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
        react?.let { send -> Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            EMOJIS.forEach { emoji -> Text(emoji, fontSize = 28.sp, modifier = Modifier.clickable { send(emoji) }.padding(4.dp)) }
        } }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            reply?.let { Tile(Icons.Default.Reply, "پاسخ", Chip, it) }
            copy?.let { Tile(Icons.Default.ContentCopy, "کپی", Chip, it) }
            forward?.let { Tile(Icons.Default.Forward, "فوروارد", Chip, it) }
            edit?.let { Tile(Icons.Default.Edit, "ویرایش", Chip, it) }
        }
        save()
        pinIt?.let { DropdownMenuItem(text = { Text("📌 سنجاق کردن") }, onClick = it) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        DropdownMenuItem(text = { Text("حذف برای من", color = themed(0xFFFF7B93)) }, onClick = deleteMine)
        deleteAll?.let { DropdownMenuItem(text = { Text("حذف برای همه", color = themed(0xFFFF7B93)) }, onClick = it) }
    }
}

@Composable
fun SectionHeader(title: String, add: () -> Unit) = Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, color = Color.White, fontSize = 24.sp, modifier = Modifier.weight(1f))
    FilledIconButton(onClick = add) { Icon(Icons.Default.Add, "افزودن") }
}

@Composable
fun ListRow(title: String, sub: String, avatar: String, menu: () -> Unit, click: () -> Unit) =
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(22.dp)).background(Panel)
        .combinedClickable(onClick = click, onLongClick = menu).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).clip(CircleShape)) { RemoteAvatar(avatar, title, 48.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp, maxLines = 1)
            if (sub.isNotBlank()) Text(sub, color = themed(0xFF9D97C4), fontSize = 12.sp, maxLines = 1)
        }
        IconButton(onClick = menu) { Icon(Icons.Default.MoreVert, "گزینه‌ها", tint = Soft) }
    }

@Composable
fun ProfileHeader(avatar: String, name: String, handle: String, badge: @Composable () -> Unit = {}) =
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { drawArc(Purple, 120f, 270f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)) }
            Box(Modifier.size(112.dp).clip(CircleShape)) { RemoteAvatar(avatar, name, 112.dp) }
            Box(Modifier.align(Alignment.BottomEnd)) { badge() }
        }
        Text(name, color = Color.White, fontSize = 22.sp, modifier = Modifier.padding(top = 10.dp))
        Text(handle, color = Soft, fontSize = 13.sp)
    }

@Composable
fun AboutCard(bio: String) {
    if (bio.isNotBlank()) Column(Modifier.fillMaxWidth().background(Chip, RoundedCornerShape(20.dp)).padding(16.dp)) {
        Text("درباره", color = themed(0xFF9D97C4), fontSize = 12.sp)
        Text(bio, color = Color.White, fontSize = 14.sp)
    }
}

@Composable
fun QuickAction(icon: ImageVector, label: String, click: () -> Unit) = Tile(icon, label, Chip, click)

@Composable
fun ContactSheet(avatar: String, name: String, handle: String, bio: String, close: () -> Unit) =
    ModalBottomSheet(close, containerColor = Panel) {
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ProfileHeader(avatar, name, handle)
            ProfilePhotos(handle, false)
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                QuickAction(Icons.Default.Chat, "پیام", close)
                QuickAction(Icons.Default.ContentCopy, "کپی شناسه") { clipboard.setText(androidx.compose.ui.text.AnnotatedString(handle.filter { it != '\u2066' && it != '\u2069' })) }
            }
            AboutCard(bio)
        }
    }

@Composable
fun SearchFilter(query: String, onQuery: (String) -> Unit, options: List<String> = emptyList(), selected: String = "", onSelect: (String) -> Unit = {}) {
    OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(22.dp),
        placeholder = { Text("جستجو") }, leadingIcon = { Icon(Icons.Default.Search, null, tint = Soft) })
    if (options.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { FilterChip(selected == it, { onSelect(it) }, { Text(it) }) }
    }
}
