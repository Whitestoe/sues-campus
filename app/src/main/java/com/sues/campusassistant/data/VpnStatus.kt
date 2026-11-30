package com.sues.campusassistant.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

object VpnStatus {
    @Suppress("DEPRECATION")
    fun isConnected(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.allNetworks.any { network ->
            manager.getNetworkCapabilities(network)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        }
    }

}
