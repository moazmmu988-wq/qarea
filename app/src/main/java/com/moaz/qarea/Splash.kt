package com.moaz.qarea

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AmiriBold = FontFamily(Font(R.font.amiri_bold))
private val AmiriRegular = FontFamily(Font(R.font.amiri_regular))
private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

/**
 * The launch motion, reimplemented natively from the CSS reference
 * (moazmmu988-wq/intro). One master clock; every element is a keyframe track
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

/** Sample a keyframe track the way CSS does: a stop's easing drives the segment after it. */
internal fun track(t: Float, vararg keys: K): Float {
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

/** The book group's opacity: full while it opens, then down to a 14% silhouette. */
private fun bookAlpha(t: Float) =
    track(t, K(0f, 1f), K(0.66f, 1f, Launch.settle), K(0.97f, 0.14f), K(1f, 0.14f))

/**
 * Launch screen. Owns its own motion and holds until the app reports [loaded].
 *
 * - It never disappears on a timer: the motion plays out (4.4s) and the last
 *   frame then holds until [loaded] is true. No spinner, ever.
 * - Slow loading just means it holds longer, with the gold rail still sliding.
 * - Reduced motion (animator scale 0) jumps straight to the end state.
 * - Only transform and opacity animate; the glow is a radial gradient.
 *
 * [frozenAtMs] is a debug-only hook for the instrumented tests: it pins the
 * timeline to one instant so each frame can be photographed. Release passes null.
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
        // The reference is a full viewport. Android lays the content below the status
        // bar, so the stage is laid out over the whole window and shifted back up:
        // same proportions as the reference, no window flags touched.
        val dn = LocalDensity.current
        val inset = with(dn) { WindowInsets.statusBars.getTop(dn).toDp() }
        val stageH = maxHeight + inset
        val wDp = maxWidth
        val vmin: Dp = minOf(wDp.value, stageH.value).dp
        val bookH = vmin * 0.54f

        Box(
            Modifier
                .fillMaxWidth()
                .height(stageH)
                .absoluteOffset(x = 0.dp, y = -inset)
        ) {
            Glow(clock, wDp, stageH)

            Vignette(wDp, stageH)

            Book(clock = clock, bookH = bookH, coverW = vmin * 0.38f, top = stageH * 0.38f - bookH / 2f)

            Name(clock = clock, vmin = vmin, h = stageH)

            Rail(clock = clock, w = wDp, h = stageH, still = still)
        }
    }
}

/** The warm light that spills out of the opening: a radial gradient, scaled and faded. */
@Composable
private fun BoxScope.Glow(clock: Animatable<Float, AnimationVector1D>, w: Dp, h: Dp) {
    val d = maxOf(w.value, h.value).dp * 0.96f
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .absoluteOffset(x = 0.dp, y = h * 0.38f - d / 2f)
            .width(d)
            .height(d)
            .graphicsLayer {
                val t = clock.value
                val s = track(
                    t,
                    K(0f, 0.32f), K(0.30f, 0.32f, Launch.glowIn),
                    K(0.68f, 1f, Launch.settle), K(0.92f, 1.18f, Launch.settle), K(1f, 1.22f)
                )
                scaleX = s
                scaleY = s
                alpha = track(
                    t,
                    K(0f, 0f), K(0.30f, 0f, Launch.glowIn),
                    K(0.68f, 0.70f, Launch.settle), K(0.92f, 0.12f, Launch.settle), K(1f, 0.07f)
                )
            }
            .background(
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0x6BFAEED0),
                        0.11f to Color(0x3DE8B65A),
                        0.24f to Color(0x1BC9A227),
                        0.40f to Color(0x0AC9A227),
                        0.62f to Color(0x00C9A227),
                        1.00f to Color(0x00C9A227)
                    )
                )
            )
    )
}

/** One panel of the book. [openDeg] is the reference's --open angle for that layer. */
private class Panel(
    val openDeg: Float,
    val insetTop: Dp,
    val shrinkH: Dp,
    val shrinkW: Dp,
    val delayMs: Int,
    val cover: Boolean = false
)

private val LeftPanels = listOf(
    Panel(-20f, 0.dp, 0.dp, 0.dp, 0, cover = true),
    Panel(-15f, 3.dp, 6.dp, 5.dp, 80),
    Panel(-10f, 5.dp, 10.dp, 7.dp, 150),
    Panel(-5f, 7.dp, 14.dp, 9.dp, 220)
)

/** The gutter shading: dark at the spine, a bright sliver just inside it, gold fading out. */
private fun gutterBrush(left: Boolean): Brush {
    val fromSpine = arrayOf(
        0.00f to Color(0x8C000000),
        0.03f to Color(0x2E000000),
        0.07f to Color(0x57FFEEC4),
        0.16f to Color(0x29E8B65A),
        0.34f to Color(0x0DC9A227),
        0.66f to Color(0x00000000),
        1.00f to Color(0x00000000)
    )
    val stops = if (left) {
        fromSpine.map { (d, c) -> (1f - d) to c }.sortedBy { it.first }.toTypedArray()
    } else {
        fromSpine
    }
    return Brush.horizontalGradient(colorStops = stops)
}

/**
 * The book: cover then three page layers on each side, hinged on the spine and
 * fanned open in perspective, inside a group tilted back 26 degrees.
 */
@Composable
private fun BoxScope.Book(clock: Animatable<Float, AnimationVector1D>, bookH: Dp, coverW: Dp, top: Dp) {
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .absoluteOffset(x = 0.dp, y = top)
            .width(coverW * 2f + 24.dp)
            .height(bookH)
            .graphicsLayer {
                val t = clock.value
                rotationX = 26f
                cameraDistance = 760f * density
                transformOrigin = TransformOrigin(0.5f, 0.5f)
                alpha = bookAlpha(t)
            }
    ) {
        LeftPanels.forEach { p ->
            PanelBox(clock, p, bookH, coverW, left = true)
            PanelBox(clock, p, bookH, coverW, left = false)
        }
        // The hairline that grows, then thickens into the spine, with the soft
        // halo the reference gets from its box-shadow. Inside the group, so it
        // fades with the book exactly as the reference nests it.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .absoluteOffset(x = 0.dp, y = bookH / 2f - (bookH * 1.03f) / 2f)
                .width(0.dp)
                .height(bookH * 1.03f)
                .graphicsLayer {
                    val t = clock.value
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                    scaleY = track(t, K(0f, 0f, Launch.spineGrow), K(0.32f, 1f, Launch.spineThick), K(1f, 1f))
                    scaleX = track(t, K(0f, 1f), K(0.32f, 1f, Launch.spineThick), K(0.41f, 2.4f), K(1f, 2.4f))
                    alpha = track(t, K(0f, 0f, Launch.spineGrow), K(0.32f, 1f, Launch.settle), K(0.90f, 1f), K(1f, 0.35f))
                }
        ) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredWidth(18.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0x00C9A227), Color(0x08C9A227), Color(0x12C9A227),
                                Color(0x08C9A227), Color(0x00C9A227)
                            )
                        )
                    )
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .requiredWidth(8.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0x00E8B65A), Color(0x1FE8B65A), Color(0x33E8B65A),
                                Color(0x1FE8B65A), Color(0x00E8B65A)
                            )
                        )
                    )
            )
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0x4DC9A227), GoldSoft, Color(0xFFFFF7DD), Gold, Color(0x4DC9A227))
                        )
                    )
            )
        }
    }
}

@Composable
private fun BoxScope.PanelBox(
    clock: Animatable<Float, AnimationVector1D>,
    p: Panel,
    bookH: Dp,
    coverW: Dp,
    left: Boolean
) {
    val w = coverW - p.shrinkW
    val h = bookH - p.shrinkH
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .absoluteOffset(x = if (left) -(w / 2f) else (w / 2f), y = p.insetTop + h / 2f - bookH / 2f)
            .width(w)
            .height(h)
            .graphicsLayer {
                val tt = ((clock.value * Launch.MS - p.delayMs) / Launch.MS).coerceIn(0f, 1f)
                val a = track(tt, K(0f, 90f), K(0.31f, 90f, Launch.open), K(0.78f, p.openDeg), K(1f, p.openDeg))
                rotationY = if (left) a else -a
                cameraDistance = 760f * density
                transformOrigin = TransformOrigin(if (left) 1f else 0f, 0.5f)
            }
            .background(Brush.verticalGradient(listOf(Color(0xFF241C11), Color(0xFF0E0C09))))
            .background(gutterBrush(left))
            .border(1.dp, Color(0x12C9A227))
    ) {
        if (p.cover) {
            // The page block seen from the outside edge of the cover.
            Box(
                Modifier
                    .align(Alignment.Center)
                    .absoluteOffset(x = if (left) 3.dp - w / 2f else w / 2f - 3.dp, y = 0.dp)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x9EF5E8C8), Color(0x80D6C092), Color(0x73786442))
                        )
                    )
            )
        }
        // The lit edge of each leaf, on the spine side.
        Box(
            Modifier
                .align(Alignment.Center)
                .absoluteOffset(x = if (left) -(w / 2f) + 0.5.dp else w / 2f - 0.5.dp, y = 0.dp)
                .width(1.dp)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(listOf(Color(0x33F0DCA8), Color(0x0FF0DCA8)))
                )
        )
    }
}

/** The name surfacing as the book finishes opening: up 10px, 103% to 100%, fading in. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun BoxScope.Name(clock: Animatable<Float, AnimationVector1D>, vmin: Dp, h: Dp) {
    val dn = LocalDensity.current
    // 19vmin of the short edge. Measured on the emulator: both Dp.toSp() and
    // px.toSp() come out 22% small there because the device font scale is baked in
    // twice, so the size is set in sp straight from the vmin value, which renders
    // as exactly 19% of the short edge.
    val nameSize = (vmin.value * 0.19f).sp
    // Amiri's ascent leaves the ink ~0.45em below the top of its line box; the
    // reference puts the ink at 60.1% of the screen, so the block is lifted by that
    // (measured against the reference rendered with its own Amiri, not a fallback).
    val inkLift = with(dn) { nameSize.toPx() } * 0.45f
    val glowPx = with(dn) { 18.dp.toPx() }
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .absoluteOffset(x = 0.dp, y = h * 0.59f)
            .fillMaxWidth()
            .graphicsLayer {
                val t = clock.value
                alpha = track(t, K(0f, 0f), K(0.68f, 0f, Launch.name), K(0.94f, 0.88f), K(1f, 0.88f))
                translationY = -inkLift + track(t, K(0f, 10f), K(0.68f, 10f, Launch.name), K(0.94f, 0f), K(1f, 0f)) * density
                val s = track(t, K(0f, 1.03f), K(0.68f, 1.03f, Launch.name), K(0.94f, 1f), K(1f, 1f))
                scaleX = s
                scaleY = s
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Text(
            text = "طلل",
            style = TextStyle(
                color = Color(0xFFEDE1C9),
                fontFamily = AmiriRegular,
                fontSize = nameSize,
                lineHeight = nameSize * 1.2f,
                textAlign = TextAlign.Center,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                shadow = Shadow(
                    color = Color(0x2EE8B65A),
                    offset = Offset.Zero,
                    blurRadius = glowPx
                )
            )
        )
    }
}

/**
 * The 1px rail under the name. Once the motion has settled it keeps a bright
 * segment crossing it every 2.2s, so the hold never looks frozen.
 */
@Composable
private fun BoxScope.Rail(clock: Animatable<Float, AnimationVector1D>, w: Dp, h: Dp, still: Boolean) {
    val railW = minOf(w * 0.44f, 200.dp)
    val slide = rememberInfiniteTransition(label = "rail").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "runner"
    )
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .absoluteOffset(x = 0.dp, y = h * 0.75f)
            .width(railW)
            .height(1.dp)
            .clipToBounds()
            .graphicsLayer {
                alpha = track(clock.value, K(0f, 0f), K(0.44f, 0f, Launch.name), K(0.60f, 0.85f), K(1f, 0.85f))
            }
            .background(Color(0x29C9A227))
    ) {
        Box(
            Modifier
                .width(railW * 0.44f)
                .height(1.dp)
                .graphicsLayer {
                    val f = if (still) 0.60f else slide.value
                    translationX = (-1.10f + 3.50f * f) * size.width
                }
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0x00C9A227),
                            Color(0xD9E8B65A),
                            Color(0xFFFFF7DD),
                            Color(0xD9E8B65A),
                            Color(0x00C9A227)
                        )
                    )
                )
        )
    }
}
/** Shown once, on first run only. */
@Composable
fun IntroScreen(onDone: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(InkDeep, Ink))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "قبل ما تبدأ",
                color = Cream,
                fontFamily = AmiriBold,
                fontSize = Type.display
            )
            Box(
                Modifier
                    .padding(vertical = Space.m)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(GoldHair)
            )
            Text(
                text = "كل كتاب في طلل مجاني وقانوني ١٠٠٪.\n\n" +
                    "المصدر مؤسسة هنداوي (hindawi.org): كتب في الملكية العامة، أو منشورة بإذن أصحابها، ومتاحة للتحميل مجانًا.\n\n" +
                    "مفيش اشتراك، ومفيش إعلانات، ومفيش كتاب مرفوع من غير حق.",
                color = Muted,
                fontFamily = Tajawal,
                fontSize = Type.body,
                lineHeight = Type.bodyLine,
                textAlign = TextAlign.Center
            )
            Box(
                Modifier
                    .padding(top = Space.l)
                    .fillMaxWidth(0.58f)
                    .border(1.dp, Gold.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .clickable { onDone() }
                    .padding(vertical = Space.m)
                    .semantics { contentDescription = "intro-done" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "أبدأ القراءة",
                    color = GoldSoft,
                    fontFamily = Tajawal,
                    fontSize = Type.subtitle
                )
            }
        }
    }
}

/**
 * The reference's stage vignette (.stage::after): a soft black ellipse closing
 * the corners, 125% of the width by 95% of the height, centred at 50%/40%.
 */
@Composable
private fun BoxScope.Vignette(w: Dp, h: Dp) {
    Canvas(Modifier.fillMaxSize()) {
        val cy = size.height * 0.40f
        val ry = size.height * 0.95f
        val sx = (size.width * 1.25f) / ry
        scale(scaleX = sx, scaleY = 1f, pivot = Offset(size.width / 2f, cy)) {
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.00f to Color.Transparent,
                        0.34f to Color.Transparent,
                        1.00f to Color(0x99000000)
                    ),
                    center = Offset(size.width / 2f, cy),
                    radius = ry
                ),
                topLeft = Offset(-size.width, -size.height),
                size = Size(size.width * 3f, size.height * 3f)
            )
        }
    }
}
