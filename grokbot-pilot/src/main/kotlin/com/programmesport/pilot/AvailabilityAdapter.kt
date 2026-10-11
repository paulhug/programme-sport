package com.programmesport.pilot

import com.programmesport.CoachTrajectory
import com.programmesport.pilot.vendor.StructuredAvailability
import java.time.Instant
import java.time.ZoneId

/**
 * Adaptateur Android du composant Mistral `StructuredAvailability`.
 *
 * Défaut D1 constaté dans le composant (lecture du contrat + test JVM) : `dayOfWeek(now)` calcule
 * le jour en UTC. Pour une personne en Europe/Paris, lundi 00:30 locale = dimanche 22:30 UTC :
 * le budget du dimanche serait appliqué le lundi. L'adaptateur ne modifie PAS le code Mistral ;
 * il convertit l'instant en « même date-heure murale » exprimée en UTC avant l'appel, ce qui
 * rend le jour de semaine local. Correction proposée à Mistral : paramètre `zone: ZoneId`.
 */
object AvailabilityAdapter {
    fun localWallClockAsUtc(now: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC).toEpochMilli()

    fun localDayOfWeek(now: Long, zone: ZoneId): Int = Instant.ofEpochMilli(now).atZone(zone).dayOfWeek.value

    fun filterForToday(
        trajectory: CoachTrajectory,
        availability: StructuredAvailability.WeeklyAvailability,
        now: Long,
        zone: ZoneId,
    ): StructuredAvailability.AvailabilityReport =
        StructuredAvailability.filterByToday(trajectory, availability, localWallClockAsUtc(now, zone))
}
