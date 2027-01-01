package com.example.p2p

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

var lightMode by mutableStateOf(false)

/** 68: the dark palette as written, or its light counterpart. */
internal fun themed(argb: Long): Color {
    val color = Color(argb)
    if (!lightMode) return color
    return when {
        argb == 0xFFF1EEFF -> Color(0xFF17142E)
        argb == 0xFF9D97C4 -> Color(0xFF5F5985)
        color.luminance() < 0.08f -> lerp(color, Color.White, 0.92f).copy(alpha = color.alpha)
        else -> color
    }
}
