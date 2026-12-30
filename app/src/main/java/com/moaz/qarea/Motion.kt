package com.moaz.qarea

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/**
 * Two tiers of motion for the whole app.
 *
 * Light: navigation, taps, chips, opening and closing things.
 * Heavy: page turns and the launch animation only.
 *
 * The animation pass swaps the values here (and the bodies of SplashScreen and
 * PageTurnView) without touching any screen code.
 */
object Motion {
    const val LIGHT_MS = 180
    const val HEAVY_MS = 340
    const val LAUNCH_MS = 1200

    val Ease: Easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
}
