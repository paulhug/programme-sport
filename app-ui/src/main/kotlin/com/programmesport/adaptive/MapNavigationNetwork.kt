package com.programmesport.adaptive

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Opportunistic navigation uses the default validated unmetered Wi-Fi only. No mobile allowance. */
internal fun mapNavigationWifi(context:Context)=callbackFlow {
    val manager=context.getSystemService(ConnectivityManager::class.java)
    fun publish(caps:NetworkCapabilities?) {trySend(caps!=null &&
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))}
    val callback=object:ConnectivityManager.NetworkCallback() {
        override fun onLost(network:Network) {trySend(false)}
        override fun onCapabilitiesChanged(network:Network,caps:NetworkCapabilities)=publish(caps)
    }
    try {
        manager?.registerDefaultNetworkCallback(callback)
        publish(manager?.getNetworkCapabilities(manager.activeNetwork))
    } catch(_:SecurityException) {trySend(false)}
    awaitClose {try {manager?.unregisterNetworkCallback(callback)} catch(_:Exception) {}}
}.distinctUntilChanged()
