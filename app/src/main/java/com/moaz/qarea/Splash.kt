package com.moaz.qarea

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AmiriBold = FontFamily(Font(R.font.amiri_bold))
private val Tajawal = FontFamily(Font(R.font.tajawal_regular))

/**
 * Launch screen. Owns its own motion and holds until the app reports [loaded].
 *
 * Rules the animation pass must keep:
 * - It never disappears on a timer: it ends only when [loaded] is true and its
 *   own motion has settled. If loading finishes early the motion still plays out.
 * - If loading is slow it holds the last frame, with the gold line under it
 *   showing the wait. No spinner ever appears behind it.
 */
@Composable
fun SplashScreen(loaded: Boolean, progress: Float, onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    var motionDone by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(durationMillis = Motion.LAUNCH_MS, easing = Motion.Ease))
        motionDone = true
    }
    LaunchedEffect(motionDone, loaded) {
        if (motionDone && loaded) onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(InkDeep, Ink, Ink))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "رَفّ",
                color = Cream,
                fontFamily = AmiriBold,
                fontSize = 64.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = appear.value
                    translationY = (1f - appear.value) * 18f
                }
            )
            Box(
                Modifier
                    .padding(top = 18.dp)
                    .width(120.dp)
                    .height(1.dp)
                    .graphicsLayer { alpha = appear.value * 0.9f }
                    .background(GoldLine)
            )
            Text(
                text = "مكتبتك الخاصة",
                color = Muted,
                fontFamily = Tajawal,
                fontSize = 13.sp,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .graphicsLayer { alpha = appear.value }
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Bottom
        ) {
            Box(
                Modifier
                    .fillMaxWidth(0.42f)
                    .height(2.dp)
                    .background(GoldLine)
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(Gold)
                )
            }
        }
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
                fontSize = 34.sp
            )
            Box(
                Modifier
                    .padding(vertical = 18.dp)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(GoldLine)
            )
            Text(
                text = "كل كتاب في رَفّ مجاني وقانوني ١٠٠٪.\n\n" +
                    "المصدر مؤسسة هنداوي (hindawi.org): كتب في الملكية العامة، أو منشورة بإذن أصحابها، ومتاحة للتحميل مجانًا.\n\n" +
                    "مفيش اشتراك، ومفيش إعلانات، ومفيش كتاب مرفوع من غير حق.",
                color = Muted,
                fontFamily = Tajawal,
                fontSize = 14.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center
            )
            Box(
                Modifier
                    .padding(top = 30.dp)
                    .fillMaxWidth(0.62f)
                    .background(Gold, RoundedCornerShape(14.dp))
                    .clickable { onDone() }
                    .padding(vertical = 16.dp)
                    .semantics { contentDescription = "intro-done" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "يلا نقرأ",
                    color = Ink,
                    fontFamily = Tajawal,
                    fontSize = 16.sp
                )
            }
        }
    }
}
