package com.sues.campusassistant.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * 首页级共享壁钟：默认 60 秒校准一次，回到前台立即校准。
 * 只有需要秒级倒计时（例如运行中的洗衣订单）时才传 1 秒，避免首页每秒全量重组。
 */
@Composable
fun rememberHomeNowMillis(intervalMillis: Long = 60_000L): Long {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillis = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(lifecycleOwner, intervalMillis) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            kotlinx.coroutines.delay(intervalMillis)
        }
    }
    return nowMillis
}