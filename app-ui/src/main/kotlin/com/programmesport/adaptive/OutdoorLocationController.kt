package com.programmesport.adaptive

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.LocationProvider
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.MainThread
import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorLocationState
import com.programmesport.OutdoorLocationStatus
import com.programmesport.OutdoorProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Location is an ephemeral Outdoor session, never a service or a stored track.
 * Consent and runtime permission requests belong to the visible UI. This controller reads
 * Android's providers directly and publishes coordinates only to its local renderer/engine.
 * All entry points and provider callbacks run on the main thread.
 */
@MainThread
class OutdoorLocationController internal constructor(
    context: Context,
    private val nowNanos: () -> Long,
    private val requestCurrent: ((String, CancellationSignal, (Location?) -> Unit) -> Unit)? = null,
    private val requestProvider: ((LocationManager, String, LocationListener) -> Unit)?,
) : AutoCloseable {
    constructor(
        context: Context,
        nowNanos: () -> Long = SystemClock::elapsedRealtimeNanos,
    ) : this(context, nowNanos, null, null)

    private val context = context.applicationContext
    private val manager = this.context.getSystemService(LocationManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val mutableState = MutableStateFlow(OutdoorLocationState())
    val state: StateFlow<OutdoorLocationState> = mutableState.asStateFlow()
    private var enabled = false
    private var foreground = false
    private var closed = false
    private var generation = 0L
    private var listener: LocationListener? = null
    private val currentRequests = mutableListOf<CancellationSignal>()
    private var lastCurrentRequestAtNanos = 0L
    private var receiverRegistered = false
    // Snapshot includes an OEM-rejected provider so ordinary recomposition does not repeatedly
    // tear down a working fallback. A settings/permission change or explicit retry retries it.
    private var providerSnapshot = emptyList<String>()
    private var startedAtNanos = 0L
    private var registeredProviders = emptyList<String>()
    val acquisitionProbe = OutdoorLocationAcquisitionProbe(nowNanos) {
        OutdoorAcquisitionContext(registeredProviders, permission(),
            startedAtNanos.takeIf { listener != null })
    }
    private val providersChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == LocationManager.PROVIDERS_CHANGED_ACTION) refresh()
        }
    }
    private val freshnessCheck = object : Runnable {
        override fun run() {
            if (!enabled || !foreground || closed || listener == null) return
            if (permission() != mutableState.value.permission) {
                refresh()
                return
            }
            val current = mutableState.value
            val fix = current.fix
            val now = nowNanos()
            if (fix != null && !fix.fresh(now)) {
                mutableState.value = current.copy(status = OutdoorLocationStatus.STALE, fix = null)
            } else if (current.status == OutdoorLocationStatus.WAITING &&
                now - startedAtNanos > OutdoorProgress.MAX_FIX_AGE_MILLIS * 1_000_000L
            ) {
                mutableState.value = current.copy(status = OutdoorLocationStatus.UNAVAILABLE)
            }
            if (mutableState.value.status in setOf(OutdoorLocationStatus.WAITING, OutdoorLocationStatus.UNAVAILABLE,
                    OutdoorLocationStatus.STALE) && now - lastCurrentRequestAtNanos >= 15_000_000_000L) {
                listener?.let { requestFreshLocations(it, generation) }
            }
            handler.postDelayed(this, 1_000L)
        }
    }

    /** Only true while the user has opted in AND Outdoor is resumed and visible. */
    fun setSession(enabled: Boolean, foreground: Boolean) {
        if (closed) return
        this.enabled = enabled
        this.foreground = foreground
        refresh()
    }

    /** Re-evaluate permissions and device provider settings after the native dialogs return. */
    @SuppressLint("MissingPermission")
    fun refresh() {
        if (closed) return
        val permission = permission()
        if (!enabled || !foreground) {
            stopCallbacks()
            mutableState.value = OutdoorLocationState(OutdoorLocationStatus.INACTIVE, permission)
            return
        }
        if (permission == OutdoorLocationPermission.NONE) {
            stopCallbacks()
            mutableState.value = OutdoorLocationState(OutdoorLocationStatus.DENIED, permission)
            return
        }
        val locationManager = manager
        if (locationManager == null) {
            stopCallbacks()
            mutableState.value = OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE, permission)
            return
        }
        try {
            // Android, not the application, applies coarse obfuscation to each provider.
            // GPS can provide an approximate point without a network provider or map network.
            val wanted = buildList {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
                add(LocationManager.GPS_PROVIDER); add(LocationManager.NETWORK_PROVIDER)
            }
            val available = if (locationManager.isLocationEnabled)
                locationManager.getProviders(true).filter { it in wanted }.sorted()
            else emptyList()
            if (!receiverRegistered) {
                context.registerReceiver(providersChanged, IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION),
                    Context.RECEIVER_NOT_EXPORTED)
                receiverRegistered = true
            }
            if (available.isEmpty()) {
                stopLocationListener()
                val disabled = !locationManager.isLocationEnabled || locationManager.getProviders(false).any { it in wanted }
                mutableState.value = OutdoorLocationState(
                    if (disabled) OutdoorLocationStatus.DISABLED else OutdoorLocationStatus.UNAVAILABLE,
                    permission,
                )
                return
            }
            if (listener != null && permission == mutableState.value.permission && available == providerSnapshot) return
            val previous = mutableState.value.takeIf { it.permission == permission }?.fix
                ?.takeIf { it.fresh(nowNanos()) && it.provider in available }
            stopLocationListener()
            mutableState.value = OutdoorLocationState(
                if (previous != null) OutdoorLocationStatus.ACTIVE else OutdoorLocationStatus.WAITING,
                permission, previous,
            )
            startedAtNanos = nowNanos()
            val sessionGeneration = generation
            val callback = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (!isCurrent(sessionGeneration)) return
                    if (permission() != mutableState.value.permission) {
                        refresh()
                        return
                    }
                    val incoming = OutdoorLocationFix(
                        point = GeoPoint(location.latitude, location.longitude),
                        accuracyM = if (location.hasAccuracy()) location.accuracy.toDouble() else null,
                        elapsedRealtimeNanos = location.elapsedRealtimeNanos,
                        provider = location.provider,
                    )
                    val old = mutableState.value.fix
                    val receivedAt = nowNanos()
                    val beforeAcquisition=incoming.elapsedRealtimeNanos<startedAtNanos
                    val accepted = if(beforeAcquisition)old else OutdoorProgress.acceptedFix(old, incoming, receivedAt)
                    val changed = accepted != null && accepted != old
                    val reason = when {
                        changed -> OutdoorFixSelectionReason.ACCEPTED
                        !incoming.valid() -> OutdoorFixSelectionReason.INVALID
                        incoming.ageMillis(receivedAt) == null -> OutdoorFixSelectionReason.FUTURE
                        !incoming.fresh(receivedAt) -> OutdoorFixSelectionReason.STALE
                        beforeAcquisition -> OutdoorFixSelectionReason.OLDER
                        incoming == old -> OutdoorFixSelectionReason.DUPLICATE
                        old != null && incoming.elapsedRealtimeNanos < old.elapsedRealtimeNanos -> OutdoorFixSelectionReason.OLDER
                        old != null && incoming.elapsedRealtimeNanos == old.elapsedRealtimeNanos -> OutdoorFixSelectionReason.SAME_TIME_NOT_MORE_PRECISE
                        else -> OutdoorFixSelectionReason.POORER_PRECISION
                    }
                    acquisitionProbe.observation(changed, reason, incoming.ageMillis(receivedAt))
                    if (accepted != null && accepted != old) {
                        mutableState.value = OutdoorLocationState(OutdoorLocationStatus.ACTIVE, permission, accepted)
                        acquisitionProbe.published(receivedAt)
                    } else if (old != null && !old.fresh(receivedAt)) {
                        mutableState.value = OutdoorLocationState(OutdoorLocationStatus.STALE, permission)
                    }
                }
                override fun onProviderEnabled(provider: String) {
                    if (isCurrent(sessionGeneration)) refresh()
                }
                override fun onProviderDisabled(provider: String) {
                    if (isCurrent(sessionGeneration)) refresh()
                }
                @Deprecated("Legacy Android provider availability callback")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
                    if (!isCurrent(sessionGeneration)) return
                    if (permission() != mutableState.value.permission) { refresh(); return }
                    // An unavailable network provider must not erase a fresh GPS (or fused) fix.
                    // Freshness remains checked independently; provider accuracy is not a guarantee.
                    if (status != LocationProvider.AVAILABLE && mutableState.value.fix?.fresh(nowNanos()) != true) {
                        mutableState.value = OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE, permission)
                    }
                }
            }
            listener = callback
            val registered = mutableListOf<String>()
            for (provider in available) {
                try {
                    if (requestProvider == null) {
                        locationManager.requestLocationUpdates(provider, 2_000L, 0f, callback, Looper.getMainLooper())
                    } else requestProvider.invoke(locationManager, provider, callback)
                    registered += provider
                } catch (_: IllegalArgumentException) {
                    // A provider can disappear between enumeration and registration.
                } catch (failure: SecurityException) {
                    // Some OEM providers reject a coarse request. Keep another Android
                    // provider when allowed; full revocation must remove any partial request.
                    if (permission() == OutdoorLocationPermission.NONE) throw failure
                }
            }
            if (registered.isEmpty()) {
                stopLocationListener()
                mutableState.value = OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE, permission)
            } else {
                providerSnapshot = available
                registeredProviders = registered.toList()
                if (mutableState.value.fix?.provider !in registered) {
                    mutableState.value = OutdoorLocationState(OutdoorLocationStatus.WAITING, permission)
                }
                // A cancellable foreground one-shot requests a current observation at activation,
                // rather than waiting only for subsequent provider updates. No last-known read.
                // Keep continuous provider updates as fallback when an OEM rejects this API.
                requestFreshLocations(callback, sessionGeneration)
                handler.postDelayed(freshnessCheck, 1_000L)
            }
        } catch (_: SecurityException) {
            stopCallbacks()
            val currentPermission = permission()
            mutableState.value = OutdoorLocationState(
                if (currentPermission == OutdoorLocationPermission.NONE) OutdoorLocationStatus.DENIED else OutdoorLocationStatus.UNAVAILABLE,
                currentPermission,
            )
        } catch (_: IllegalArgumentException) {
            stopCallbacks()
            mutableState.value = OutdoorLocationState(OutdoorLocationStatus.UNAVAILABLE, permission)
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestFreshLocations(callback: LocationListener, ticket: Long) {
        currentRequests.forEach { it.cancel() }; currentRequests.clear()
        lastCurrentRequestAtNanos = nowNanos()
        // Ask each registered provider: an unresponsive fused provider must not hold up GPS
        // or a network observation. Continuous updates remain the fallback on OEM rejection.
        for (provider in registeredProviders) {
            if(!isCurrent(ticket) || listener!==callback)return
            val signal = CancellationSignal()
            currentRequests += signal
            val reply: (Location?) -> Unit = { fix ->
                if (isCurrent(ticket) && !signal.isCanceled) {
                    if (fix != null) callback.onLocationChanged(fix) else acquisitionProbe.emptyCurrentResponse()
                }
            }
            try {
                if (requestCurrent != null) requestCurrent.invoke(provider, signal, reply)
                else if (requestProvider == null) manager?.getCurrentLocation(provider,
                    android.location.LocationRequest.Builder(0L)
                        .setDurationMillis(15_000L).build(), signal, context.mainExecutor, reply)
            } catch (_: IllegalArgumentException) { /* Continuous fallback remains registered. */ }
              catch (_: SecurityException) { if (permission() == OutdoorLocationPermission.NONE) { refresh(); return } }
        }
    }

    private fun permission(): OutdoorLocationPermission = when {
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ->
            OutdoorLocationPermission.PRECISE
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ->
            OutdoorLocationPermission.APPROXIMATE
        else -> OutdoorLocationPermission.NONE
    }

    private fun isCurrent(sessionGeneration: Long): Boolean =
        !closed && enabled && foreground && listener != null && generation == sessionGeneration

    private fun stopLocationListener() {
        generation++
        acquisitionProbe.end()
        currentRequests.forEach { it.cancel() }
        currentRequests.clear()
        handler.removeCallbacks(freshnessCheck)
        listener?.let { callback ->
            try { manager?.removeUpdates(callback) } catch (_: SecurityException) { /* Revocation must still clear local state. */ }
        }
        listener = null
        providerSnapshot = emptyList()
        registeredProviders = emptyList()
    }

    private fun stopCallbacks() {
        stopLocationListener()
        if (receiverRegistered) {
            try { context.unregisterReceiver(providersChanged) } catch (_: IllegalArgumentException) { /* Already detached. */ }
            receiverRegistered = false
        }
    }

    override fun close() {
        enabled = false
        foreground = false
        closed = true
        stopCallbacks()
        mutableState.value = OutdoorLocationState()
    }
}
