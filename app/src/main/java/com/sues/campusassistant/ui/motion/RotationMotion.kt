package com.sues.campusassistant.ui.motion

import android.animation.ValueAnimator
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

const val ROTATION_INTERVAL_MS = 4_000L
const val ROTATION_DURATION_MS = 520

private val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

object FeedbackMotion {
    const val MicroMs = 100
    const val ShortMs = 200
    const val StandardMs = 300
    const val PageMs = 400
    const val ThemeMs = 220
    const val AppearMs = 200
    const val DismissMs = 160
    const val ScrimMs = 200
    const val StateSwapMs = 200
    const val PlaceholderFadeMs = 120
    const val NeighborShiftMs = 200
    const val CommitMs = 160
    const val AutoScrollEdgeDp = 48
}

@Composable
fun rememberReduceMotion(): Boolean = remember {
    !ValueAnimator.areAnimatorsEnabled()
}

fun rotationCardTransform(reduceMotion: Boolean = false): ContentTransform {
    val duration = if (reduceMotion) FeedbackMotion.DismissMs else ROTATION_DURATION_MS
    if (reduceMotion) {
        return fadeIn(tween(duration, easing = StandardEasing)) togetherWith
            fadeOut(tween(duration, easing = StandardEasing))
    }
    return (
        slideInHorizontally(
            animationSpec = tween(duration, easing = StandardEasing),
            initialOffsetX = { width -> width / 3 },
        ) + fadeIn(tween(duration, easing = StandardEasing))
    ) togetherWith (
        slideOutHorizontally(
            animationSpec = tween(duration, easing = StandardEasing),
            targetOffsetX = { width -> -width / 3 },
        ) + fadeOut(tween(duration, easing = StandardEasing))
    )
}
