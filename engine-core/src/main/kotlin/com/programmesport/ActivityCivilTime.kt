package com.programmesport

import java.time.*
import java.time.format.TextStyle
import java.util.Locale

/** Date civile de présentation ; ne modifie ni l'instant ni la source du journal. */
object ActivityCivilTime {
    fun historicalOutdoor(a: Activity): Boolean = a.id.startsWith("outdoor-") && a.zone == "UTC" &&
        a.fieldSources["zone"] == null && a.fieldSources["at"]?.origin != Origin.MANUAL &&
        (a.rawObservationIds.any { it.startsWith("outdoor:") } || a.sources.any { it.recordId?.startsWith("outdoor:") == true })

    fun zone(a: Activity, display: ZoneId = ZoneId.systemDefault()): ZoneId =
        if (historicalOutdoor(a)) display else runCatching { ZoneId.of(a.zone) }.getOrDefault(display)

    fun at(a: Activity, display: ZoneId = ZoneId.systemDefault()): ZonedDateTime = Instant.ofEpochMilli(a.at).atZone(zone(a, display))
    fun day(a: Activity, display: ZoneId = ZoneId.systemDefault()): LocalDate = at(a, display).toLocalDate()

    fun zoneWords(zone: ZoneId): String = when (zone.id) {
        "Europe/Paris" -> "heure de Paris"
        "UTC", "Etc/UTC", "GMT", "Etc/GMT", "Z" -> "temps universel"
        else -> zone.getDisplayName(TextStyle.FULL, Locale.FRENCH)
    }
    fun context(a: Activity, display: ZoneId = ZoneId.systemDefault()): String = when {
        historicalOutdoor(a) -> "heure affichée sur cet appareil · fuseau au départ inconnu"
        zone(a, display) == display -> ""
        else -> zoneWords(zone(a, display))
    }
}
