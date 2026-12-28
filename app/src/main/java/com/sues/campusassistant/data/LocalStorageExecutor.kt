package com.sues.campusassistant.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * 本地存储写入属于用户已确认的操作，不能随页面或 ViewModel 销毁一起取消。
 * 单线程执行器保证写入顺序与 UI 操作顺序一致；它是应用级后台线程，不随页面销毁取消。
 */
object LocalStorageExecutor {
    val dispatcher: CoroutineDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "campus-storage").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    fun launch(block: suspend () -> Unit): Job = scope.launch { block() }

    fun <T> async(block: suspend () -> T): Deferred<T> = scope.async(block = { block() })
}
