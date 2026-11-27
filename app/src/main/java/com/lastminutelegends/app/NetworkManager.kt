package com.lastminutelegends.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build

class NetworkManager(
    context: Context,
    private val onConnectivityChanged: (Boolean) -> Unit,
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = publishState()
        override fun onLost(network: Network) = publishState()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) =
            publishState()
    }
    private var isRegistered = false

    fun isOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun start() {
        if (isRegistered) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                connectivityManager.registerDefaultNetworkCallback(callback)
            } else {
                val request = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                connectivityManager.registerNetworkCallback(request, callback)
            }
            isRegistered = true
        }
        publishState()
    }

    fun stop() {
        if (!isRegistered) return
        runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        isRegistered = false
    }

    private fun publishState() {
        onConnectivityChanged(isOnline())
    }
}
