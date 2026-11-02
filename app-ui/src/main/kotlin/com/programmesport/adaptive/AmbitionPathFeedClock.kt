package com.programmesport.adaptive

import com.programmesport.Pain
import com.programmesport.RestrictionGate
import com.programmesport.Settings
import java.time.ZoneId

/** Presentation clock only: no journal write or sporting decision is inferred from a wake-up. */
internal object AmbitionPathFeedClock {
    fun presentationZone(settings: Settings, deviceZone: ZoneId = ZoneId.systemDefault()): ZoneId =
        settings.timeZoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: deviceZone

    /** The next actual opening/expiry of the existing gate; no periodic calendar tick. */
    fun nextDeadline(pains: List<Pain>, now: Long): Long? = pains.flatMap { pain ->
        buildList {
            if (pain.at > now && RestrictionGate.isOpen(pain, pain.at)) add(pain.at)
            pain.until?.takeIf { it > now && RestrictionGate.isOpen(pain, now) }?.let(::add)
        }
    }.minOrNull()
}
