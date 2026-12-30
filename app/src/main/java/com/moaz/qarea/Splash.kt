package com.moaz.qarea

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AmiriBold = FontFamily(Font(R.font.amiri_bold))
private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

/**
 * The launch motion, reimplemented natively from the CSS reference
 * (moazmmu988-wq/intro). One master clock, everything else is a keyframe curve
 * off it, exactly like the reference timeline.
 */
internal object Launch {
    const val MS = 4400f

    // The cubic-beziers the reference declares, one per segment.
    val spineGrow = CubicBezierEasing(0.45f, 0.05f, 0.3f, 1f)
    val spineThick = CubicBezierEasing(0.40f, 0.05f, 0.3f, 1f)
    val open = CubicBezierEasing(0.52f, 0.04f, 0.28f, 1f)
    val glowIn = CubicBezierEasing(0.30f, 0.05f, 0.3f, 1f)
    val settle = CubicBezierEasing(0.40f, 0f, 0.5f, 1f)
    val name = CubicBezierEasing(0.22f, 0.06f, 0.3f, 1f)
}

/** One stop on a CSS-style keyframe track: value [v] reached at [at] (0..1). */
internal class K(val at: Float, val v: Float, val ease: Easing = LinearEasing)

/** Sample a keyframe track the way CSS does: the easing on a stop drives the segment after it. */
internal fun sample(t: Float, vararg keys: K): Float {
    if (t <= keys[0].at) return keys[0].v
    for (i in 0 until keys.size - 1) {
        val a = keys[i]
        val b = keys[i + 1]
        if (t <= b.at) {
            val span = b.at - a.at
            val f = if (span <= 0f) 1f else ((t - a.at) / span).coerceIn(0f, 1f)
            return a.v + (b.v - a.v) * a.ease.transform(f)
        }
    }
    return keys.last().v
}

/** Android's answer to prefers-reduced-motion: animator duration scale 0. */
internal fun reducedMotion(ctx: Context): Boolean = try {
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
} catch (e: Exception) {
    false
}

/**
 * Launch screen. Owns its own motion and holds until the app reports [loaded].
 *
 * - It never disappears on a timer: the motion plays out (4.4s) and then the
 *   frame holds until [loaded] is true. No spinner, ever.
 * - If loading is slow it keeps holding, with the gold rail still sliding.
 * - Reduced motion (animator scale 0) jumps straight to the end state.
 * - Only transform and opacity are animated; the glow is a radial gradient.
 *
 * [frozenAtMs] is a debug-only hook for the instrumented tests: it pins the
 * timeline to one instant so frames can be photographed. Release passes null.
 */
@Composable
fun SplashScreen(
    loaded: Boolean,
    onFinished: () -> Unit,
    frozenAtMs: Long? = null
) {
    val ctx = LocalContext.current
    val reduced = remember { reducedMotion(ctx) }
    val clock = remember { Animatable(0f) }
    var motionDone by remember { mutableStateOf(false) }

    LaunchedEffect(frozenAtMs) {
        if (frozenAtMs != null) {
            clock.snapTo((frozenAtMs / Launch.MS).coerceIn(0f, 1f))
            motionDone = true
        } else if (reduced) {
            clock.snapTo(1f)
            motionDone = true
        } else {
            clock.animateTo(1f, tween(Launch.MS.toInt(), easing = LinearEasing))
            motionDone = true
        }
    }
    LaunchedEffect(motionDone, loaded) {
        if (motionDone && loaded) onFinished()
    }

    val still = frozenAtMs != null || reduced

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .semantics { contentDescription = "splash-stage" }
    ) {
        val vmin: Dp = minOf(maxWidth.value, maxHeight.value).dp
        val bookH = vmin * 0.54f
        val bookTop = maxHeight * 0.38f - bookH / 2f

        // The hairline that grows, then thickens into the spine.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .absoluteOffset(x = 0.dp, y = bookTop + bookH / 2f - (bookH * 1.03f) / 2f)
                .width(2.dp)
                .height(bookH * 1.03f)
                .graphicsLayer {
                    val t = clock.value
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    scaleY = sample(t, K(0f, 0f, Launch.spineGrow), K(0.32f, 1f, Launch.spineThick), K(1f, 1f))
                    scaleX = sample(t, K(0f, 1f), K(0.32f, 1f, Launch.spineThick), K(0.41f, 2.4f), K(1f, 2.4f))
                    alpha = sample(t, K(0f, 0f, Launch.spineGrow), K(0.32f, 1f, Launch.settle), K(0.90f, 1f), K(1f, 0.35f))
                }
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0x4DC9A227),
                            GoldSoft,
                            Color(0xFFFFF7DD),
                            Gold,
                            Color(0x4DC9A227)
                        )
                    )
                )
        )
    }
}
