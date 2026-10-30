package com.programmesport.adaptive

import android.location.LocationManager
import com.programmesport.OutdoorLocationPermission

enum class OutdoorFixSelectionReason { ACCEPTED, INVALID, FUTURE, STALE, OLDER, DUPLICATE, SAME_TIME_NOT_MORE_PRECISE, POORER_PRECISION }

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
    private var lastCallbackAt: Long? = null
    private var firstCallbackMs: Long? = null
    private var measurementAgeMs: Long? = null
    private var publicationDelayMs: Long? = null
    private val reasons = mutableMapOf<OutdoorFixSelectionReason, Long>()

    internal fun begin() {
        end()
        val now = nowNanos()
        openedAt = now
        requestAgeAtOpenMs = context().requestStartedAt?.let { (now - it).coerceAtLeast(0) / 1_000_000 }
    }
    internal fun observation(retained: Boolean, reason: OutdoorFixSelectionReason? = null, ageAtReceiptMs: Long? = null) {
        val opened = openedAt ?: return
        val received = nowNanos()
        lastCallbackAt = received
        if (firstCallbackMs == null) firstCallbackMs = (received - opened).coerceAtLeast(0) / 1_000_000
        measurementAgeMs = ageAtReceiptMs
        reason?.let { reasons[it] = (reasons[it] ?: 0) + 1 }
        if (retained) {
            accepted++
            if (firstAcceptedMs == null) firstAcceptedMs = (nowNanos() - opened).coerceAtLeast(0) / 1_000_000
        } else rejected++
    }
    internal fun published(callbackReceivedAt: Long) {
        if (openedAt != null) publicationDelayMs = (nowNanos() - callbackReceivedAt).coerceAtLeast(0) / 1_000_000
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
            } }.distinct().sorted(), current.permission,
            firstCallbackMs, lastCallbackAt?.let { (nowNanos() - it).coerceAtLeast(0) / 1_000_000 },
            measurementAgeMs, publicationDelayMs, reasons.toMap())
    }
    internal fun end() {
        openedAt = null; firstAcceptedMs = null; requestAgeAtOpenMs = null
        accepted = 0; rejected = 0; emptyCurrent = 0
        lastCallbackAt = null; firstCallbackMs = null; measurementAgeMs = null; publicationDelayMs = null; reasons.clear()
    }
    override fun toString() = "OutdoorLocationAcquisitionProbe(REDACTED)"
}

internal data class OutdoorAcquisitionContext(val providers: List<String>,
    val permission: OutdoorLocationPermission, val requestStartedAt: Long?)

data class OutdoorAcquisitionSnapshot internal constructor(val observedMs: Long,
    val firstAcceptedMs: Long?, val accepted: Long, val rejected: Long, val emptyCurrent: Long,
    val requestAgeAtOpenMs: Long?, val providers: List<String>, val permission: OutdoorLocationPermission,
    val firstCallbackMs: Long? = null, val lastCallbackAgeMs: Long? = null,
    val measurementAgeAtReceiptMs: Long? = null, val publicationDelayMs: Long? = null,
    val selectionReasons: Map<OutdoorFixSelectionReason, Long> = emptyMap()) {
    override fun toString() = "OutdoorAcquisitionSnapshot(REDACTED)"
}
