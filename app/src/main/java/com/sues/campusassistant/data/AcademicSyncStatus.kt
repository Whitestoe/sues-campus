package com.sues.campusassistant.data

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 教务同步进度条的唯一数据源。
 *
 * 同步可能由多个持有者同时驱动（WebView 活动、无障碍 VPN 服务），因此用
 * owner 集合做引用计数：只有最后一个持有者 stop 后才真正收尾，避免其中一个
 * 提前停止把还在进行的同步进度条清掉；超过 [WATCHDOG_MS] 没有心跳则强制收尾。
 */
enum class AcademicSyncPhase {
    CONNECT_VPN,
    DISCONNECT_VPN,
    OTHER,
}

object AcademicSyncStatus {
    private const val WATCHDOG_MS = 120_000L

    private val handler = Handler(Looper.getMainLooper())
    private val watchdog = Runnable { forceStop() }
    private val owners = linkedSetOf<Any>()

    var running by mutableStateOf(false)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var label by mutableStateOf("")
        private set
    var phase by mutableStateOf(AcademicSyncPhase.OTHER)
        private set

    /** 必须与 [stop] 成对调用；重复 start 同一个 owner 只保留一次。 */
    fun start(owner: Any, label: String, phase: AcademicSyncPhase = AcademicSyncPhase.OTHER) {
        owners += owner
        running = true
        progress = 0
        this.label = label
        this.phase = phase
        scheduleWatchdog()
    }

    fun updateProgress(value: Int) {
        progress = value.coerceIn(0, 100)
        if (running) scheduleWatchdog()
    }

    fun stop(owner: Any) {
        owners -= owner
        if (owners.isEmpty()) clear()
    }

    /** 超时或进程级重置：无视持有者直接收尾。 */
    fun forceStop() {
        owners.clear()
        clear()
    }

    private fun clear() {
        handler.removeCallbacks(watchdog)
        running = false
        progress = 0
        label = ""
        phase = AcademicSyncPhase.OTHER
    }

    private fun scheduleWatchdog() {
        handler.removeCallbacks(watchdog)
        handler.postDelayed(watchdog, WATCHDOG_MS)
    }
}
