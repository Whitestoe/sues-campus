package com.sues.campusassistant.ui.motion

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween

const val ROTATION_INTERVAL_MS = 4_000L
const val ROTATION_DURATION_MS = 520

fun rotationCardTransform(): ContentTransform =
    (
        slideInHorizontally(
            animationSpec = tween(ROTATION_DURATION_MS),
            initialOffsetX = { width -> width / 3 },
        ) + fadeIn(tween(ROTATION_DURATION_MS))
    ) togetherWith (
        slideOutHorizontally(
            animationSpec = tween(ROTATION_DURATION_MS),
            targetOffsetX = { width -> -width / 3 },
        ) + fadeOut(tween(ROTATION_DURATION_MS))
    )
