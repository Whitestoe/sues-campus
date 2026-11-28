package com.sues.campusassistant.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object VpnStatus {
    @Suppress("DEPRECATION")
    fun isConnected(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.allNetworks.any { network ->
            manager.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

    fun canReachAcademicDirectly(): Boolean = runCatching {
        val client = OkHttpClient.Builder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .callTimeout(3, TimeUnit.SECONDS)
            .build()
        val response = client.newCall(
            Request.Builder()
                .url("https://jxfw.sues.edu.cn/student/login")
                .head()
                .build()
        ).execute()
        response.use {
            it.request.url.host == "jxfw.sues.edu.cn"
        }
    }.getOrDefault(false)
}
