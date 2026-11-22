package com.programmesport.adaptive

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

/** D46: only an explicit switch can disable the background. Missing data always means enabled. */
internal class MapBackgroundPreference(private val preferences: SharedPreferences, private val key:String=KEY, private val enabledByDefault:Boolean=true) : MutableState<Boolean> {
    private val state = mutableStateOf(preferences.getBoolean(key, enabledByDefault))
    override var value: Boolean
        get() = state.value
        set(value) { state.value = value; preferences.edit().putBoolean(key, value).apply() }
    fun refresh() { state.value = preferences.getBoolean(key, enabledByDefault) }
    override fun component1() = value
    override fun component2(): (Boolean) -> Unit = { value = it }
    companion object { const val KEY = "online"; const val FILE = "map-background" }
}

@Composable internal fun rememberMapBackgroundPreference(): MutableState<Boolean> = rememberMapPreference(MapBackgroundPreference.KEY, true)

/** A remembered network choice never starts location or restores a camera. */
@Composable internal fun rememberMapLiveTilesConsent(): MutableState<Boolean> = rememberMapPreference("private-view-consent", false)

@Composable private fun rememberMapPreference(key:String, enabledByDefault:Boolean): MutableState<Boolean> {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { context.getSharedPreferences(MapBackgroundPreference.FILE, Context.MODE_PRIVATE) }
    val choice = remember(prefs,key,enabledByDefault) { MapBackgroundPreference(prefs,key,enabledByDefault) }
    DisposableEffect(prefs,key) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, changed -> if (changed == null || changed == key) choice.refresh() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return choice
}

/** Observes connectivity only; it never activates GPS or makes a network request. */
@Composable internal fun rememberMapNetworkAvailability(): State<Boolean> {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { context.getSystemService(android.net.ConnectivityManager::class.java) }
    fun available(): Boolean = runCatching {
        val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
        caps?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(false)
    val state = remember(manager) { mutableStateOf(available()) }
    DisposableEffect(manager) {
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) { state.value = available() }
            override fun onLost(network: android.net.Network) { state.value = available() }
            override fun onCapabilitiesChanged(network: android.net.Network, capabilities: android.net.NetworkCapabilities) { state.value = available() }
        }
        val registered = runCatching { manager?.registerDefaultNetworkCallback(callback); manager != null }.getOrDefault(false)
        onDispose { if (registered) runCatching { manager?.unregisterNetworkCallback(callback) } }
    }
    return state
}
