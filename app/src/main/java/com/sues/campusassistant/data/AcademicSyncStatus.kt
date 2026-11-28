package com.sues.campusassistant.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object AcademicSyncStatus {
    var running by mutableStateOf(false)
        private set
    var progress by mutableIntStateOf(0)
        private set
    var label by mutableStateOf("")
        private set

    fun start(label: String) {
        running = true
        progress = 0
        this.label = label
    }

    fun updateProgress(value: Int) {
        progress = value.coerceIn(0, 100)
    }

    fun stop() {
        running = false
        progress = 0
        label = ""
    }
}
