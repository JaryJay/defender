package com.jaryjay.defender.detect

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network

class DnsMonitor(context: Context, private val onChange: (hasProblem: Boolean) -> Unit) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            onChange(properties.privateDnsServerName == null)
        }
    }

    fun start() = connectivity.registerDefaultNetworkCallback(callback)

    fun stop() {
        runCatching { connectivity.unregisterNetworkCallback(callback) }
    }
}

fun Context.privateDnsHost(): String? {
    val connectivity = getSystemService(ConnectivityManager::class.java)
    return connectivity.getLinkProperties(connectivity.activeNetwork)?.privateDnsServerName
}
