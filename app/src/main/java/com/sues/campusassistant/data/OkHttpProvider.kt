package com.sues.campusassistant.data

import okhttp3.OkHttpClient

/**
 * 应用级 HTTP 客户端基础配置。
 *
 * 需要不同超时策略的客户端通过 [OkHttpClient.newBuilder] 派生，共享连接池与调度器，
 * 避免每个业务客户端各建一套线程与连接资源。
 */
object OkHttpProvider {
    val shared: OkHttpClient = OkHttpClient.Builder().build()
}
