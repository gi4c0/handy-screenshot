package app.handyscreenshot

import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0E0F11)
val Panel = Color(0xFF1B1D22)
val Raised = Color(0xFF262A33)
val Well = Color(0xFF121417)
val Fg = Color(0xFFEDEEF0)
val Muted = Color(0xFFC9CCD3)
val Faint = Color(0xFF9DA2AC)
val Accent = Color(0xFF8AB4FF)

/** The 8 base colours of the Draw palette, with names for TalkBack. */
val Palette = listOf(
    "White" to 0xFFFFFFFF, "Black" to 0xFF111317, "Red" to 0xFFFF453A, "Orange" to 0xFFFF9F0A,
    "Yellow" to 0xFFFFD60A, "Green" to 0xFF30D158, "Blue" to 0xFF0A84FF, "Purple" to 0xFFBF5AF2,
).map { (name, argb) -> name to argb.toInt() }
