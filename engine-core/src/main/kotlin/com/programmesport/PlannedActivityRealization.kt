package com.programmesport

import java.time.ZoneId
import kotlinx.serialization.encodeToString

/** A manual realization starts with unknown measurements, while its CAS source stays RAW PLANNED. */
object PlannedActivityRealization {
    data class Draft(val source: Activity, val initial: Activity) {
        override fun toString() = "PlannedActivityRealization.Draft(REDACTED)"
    }
    fun prepare(source: Activity, recordedAt: Long, zone: String = source.zone): Draft {
        require(source.state == ActivityState.PLANNED) { "Choisis une activité encore prévue ; une réalisation existante ne doit pas être recréée." }
        require(recordedAt >= 0) { "La date de saisie doit être connue." }
        val actualZone = ZoneId.of(zone).id
        // Freeze mutable collections too: neither the form nor a late provider can rewrite its source.
        val expected = Codec.json.decodeFromString<Activity>(Codec.json.encodeToString(source))
        val initial = expected.copy(at = recordedAt, zone = actualZone, state = ActivityState.COMPLETED,
            duration = null, distanceM = null, rpe = null, carriedKg = null, sets = emptyList(),
            activeDuration = null, effortContinuity = EffortContinuity.PAR_DEFAULT,
            notes = null, context = "normal", corrected = false, conflicts = emptyMap(), reviewState = ReviewState.VERIFIED,
            fieldSources = expected.fieldSources.filterKeys { it in setOf("sport", "course") })
        // targets/planned/course and immutable provenance remain prescription/source metadata.
        // In particular rawObservationIds must survive the strict repository source comparison.
        return Draft(expected, initial)
    }
}
