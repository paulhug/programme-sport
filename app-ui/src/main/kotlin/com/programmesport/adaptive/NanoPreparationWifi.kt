package com.programmesport.adaptive

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Observe the default network used by AICore; no new permission, network request or download. */
internal fun nanoPreparationWifi(context: Context) = callbackFlow {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    fun publish(caps: NetworkCapabilities?) {
        trySend(caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(network: Network) { trySend(false) }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = publish(caps)
    }
    manager?.registerDefaultNetworkCallback(callback)
    publish(manager?.getNetworkCapabilities(manager.activeNetwork))
    awaitClose { manager?.unregisterNetworkCallback(callback) }
}.distinctUntilChanged()
