package com.programmesport

/** Fusion du formulaire : ses champs non touchés ne remplacent jamais les faits source. */
object ActivityFormCorrection {
    fun apply(old: Activity?, proposed: Activity, edited: Set<String>): Activity {
        if (old == null) return proposed
        if (edited.isEmpty()) return old
        val manual = proposed.sources.last { it.origin == Origin.MANUAL }
        return old.copy(
            sport = if ("sport" in edited) proposed.sport else old.sport,
            at = if ("at" in edited) proposed.at else old.at,
            zone = if ("at" in edited) proposed.zone else old.zone,
            duration = if ("duration" in edited) proposed.duration else old.duration,
            distanceM = if ("distanceM" in edited) proposed.distanceM else old.distanceM,
            rpe = if ("rpe" in edited) proposed.rpe else old.rpe,
            carriedKg = if ("carriedKg" in edited || "sport" in edited) proposed.carriedKg else old.carriedKg,
            context = if ("context" in edited) proposed.context else old.context,
            notes = if ("notes" in edited) proposed.notes else old.notes,
            sources = old.sources + manual,
            fieldSources = old.fieldSources + edited.associateWith { manual },
            course = if ("course" in edited) proposed.course else old.course,
            corrected = true,
        )
    }
}
