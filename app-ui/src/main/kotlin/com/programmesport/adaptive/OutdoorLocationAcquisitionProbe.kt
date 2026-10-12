package com.programmesport.adaptive

import android.location.LocationManager
import com.programmesport.OutdoorLocationPermission

/** Pulled only from the voluntary diagnostic. No Location, coordinate, URL or saved state. */
class OutdoorLocationAcquisitionProbe internal constructor(
    private val nowNanos: () -> Long,
    private val context: () -> OutdoorAcquisitionContext,
) {
    private var openedAt: Long? = null
    private var firstAcceptedMs: Long? = null
    private var accepted = 0L
    private var rejected = 0L
    private var emptyCurrent = 0L
    private var requestAgeAtOpenMs: Long? = null

    internal fun begin() {
        end()
        val now = nowNanos()
        openedAt = now
        requestAgeAtOpenMs = context().requestStartedAt?.let { (now - it).coerceAtLeast(0) / 1_000_000 }
    }
    internal fun observation(retained: Boolean) {
        val opened = openedAt ?: return
        if (retained) {
            accepted++
            if (firstAcceptedMs == null) firstAcceptedMs = (nowNanos() - opened).coerceAtLeast(0) / 1_000_000
        } else rejected++
    }
    internal fun emptyCurrentResponse() { if (openedAt != null) emptyCurrent++ }
    internal fun snapshot(): OutdoorAcquisitionSnapshot? {
        val opened = openedAt ?: return null
        val current = context()
        return OutdoorAcquisitionSnapshot((nowNanos() - opened).coerceAtLeast(0) / 1_000_000,
            firstAcceptedMs, accepted, rejected, emptyCurrent, requestAgeAtOpenMs,
            current.providers.map { when (it) {
                LocationManager.GPS_PROVIDER -> "GPS"
                LocationManager.NETWORK_PROVIDER -> "NETWORK"
                LocationManager.FUSED_PROVIDER -> "FUSED"
                else -> "OTHER"
            } }.distinct().sorted(), current.permission)
    }
    internal fun end() {
        openedAt = null; firstAcceptedMs = null; requestAgeAtOpenMs = null
        accepted = 0; rejected = 0; emptyCurrent = 0
    }
    override fun toString() = "OutdoorLocationAcquisitionProbe(REDACTED)"
}

internal data class OutdoorAcquisitionContext(val providers: List<String>,
    val permission: OutdoorLocationPermission, val requestStartedAt: Long?)

data class OutdoorAcquisitionSnapshot internal constructor(val observedMs: Long,
    val firstAcceptedMs: Long?, val accepted: Long, val rejected: Long, val emptyCurrent: Long,
    val requestAgeAtOpenMs: Long?, val providers: List<String>, val permission: OutdoorLocationPermission) {
    override fun toString() = "OutdoorAcquisitionSnapshot(REDACTED)"
}
