package com.moaz.qarea

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One design system for the whole app, so nothing is styled on its own.
 *
 * The mood is طلل: the traces of an abandoned camp. Still, quiet, a little
 * melancholy. Deep ink ground, warm gold used only as a hairline and a small
 * label, generous air, no decoration for its own sake.
 */

// Ground
val Ink = Color(0xFF0A0A0C)
val InkDeep = Color(0xFF07070A)
val InkLift = Color(0xFF101017)
val Card2 = Color(0xFF15151C)

// Warm metal. Gold is a hairline and a label, never a surface.
val Gold = Color(0xFFC9A227)
val GoldSoft = Color(0xFFE8B65A)
val GoldHair = Color(0x24C9A227)   // 1px rules, card borders
val GoldFaint = Color(0x14C9A227)  // download fill, progress track
val GoldText = Color(0xFFB9963A)

// Text
val Cream = Color(0xFFEDE7DA)
val Muted = Color(0xFF9A958C)
val MutedFaint = Color(0xCC9A958C)
val Error = Color(0xFFD98A7A)

val ChromeScrim = Color(0xE6080810)

/** Spacing scale. Everything is a multiple of 2, and nothing invents its own gap. */
object Space {
    val xxs = 4.dp
    val xs = 8.dp
    val s = 12.dp
    val m = 18.dp
    val l = 26.dp
    val xl = 40.dp
}

/** Type scale. Amiri for anything literary, Tajawal for anything functional. */
object Type {
    val splash = 56.sp
    val display = 34.sp
    val title = 22.sp
    val subtitle = 15.sp
    val body = 13.sp
    val bodyLine = 22.sp
    val caption = 11.sp
    val label = 12.sp
}
