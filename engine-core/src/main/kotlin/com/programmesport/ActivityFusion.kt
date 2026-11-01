package com.programmesport

import kotlin.math.abs

data class ActivityFusionResult(
    val canonical: List<Activity>,
    val unmatchedRawIds: Set<String>,
)

/** Deterministic, source-preserving reconciliation. It never averages conflicting values. */
object ActivityFusion {
    private const val START_TOLERANCE = 10 * 60 * 1000L

    fun reconcile(raw: List<RawActivityObservation>): ActivityFusionResult {
        val remaining = raw.sortedWith(compareBy<RawActivityObservation> { it.activity.at }.thenBy { it.id }).toMutableList()
        val canonical = mutableListOf<Activity>()
        while (remaining.isNotEmpty()) {
            val seed = remaining.removeAt(0)
            val group = mutableListOf(seed)
            val matches = remaining.filter { compatible(seed, it) }
            group += matches
            remaining.removeAll(matches.toSet())
            canonical += merge(group)
        }
        return ActivityFusionResult(canonical, emptySet())
    }

    fun compatible(a: RawActivityObservation, b: RawActivityObservation): Boolean {
        val x = a.activity
        val y = b.activity
        if (x.sport != y.sport || x.state != y.state) return false
        val sameExternal = x.sources.any { sx -> sx.recordId != null && y.sources.any { sy -> sx.recordId == sy.recordId } }
        if (sameExternal) return true
        if (abs(x.at - y.at) > START_TOLERANCE) return false
        val xDuration = x.duration
        val yDuration = y.duration
        val durationsCompatible = when {
            xDuration == null || yDuration == null -> true
            else -> abs(xDuration - yDuration) <= maxOf(120L, minOf(xDuration, yDuration) / 5)
        }
        val xDistance = x.distanceM
        val yDistance = y.distanceM
        val distancesCompatible = when {
            xDistance == null || yDistance == null -> true
            else -> abs(xDistance - yDistance) <= maxOf(250.0, minOf(xDistance, yDistance) * 0.08)
        }
        return durationsCompatible && distancesCompatible
    }

    private fun rank(source: Source?): Int = when (source?.origin) {
        Origin.MEASURED -> 6
        Origin.IMPORTED -> 5
        Origin.MANUAL -> 4
        Origin.ASSISTANT -> 3
        Origin.CALCULATED -> 2
        Origin.ESTIMATED -> 1
        null -> 0
    }

    private fun source(raw: RawActivityObservation, field: String): Source? =
        raw.activity.fieldSources[field] ?: raw.activity.sources.maxByOrNull(::rank)

    private fun <T> choose(group: List<RawActivityObservation>, field: String, value: (Activity) -> T?): Pair<T?, Source?> =
        group.mapNotNull { r -> value(r.activity)?.let { Triple(it, source(r, field), r.id) } }
            .sortedWith(compareByDescending<Triple<T, Source?, String>> { if (it.second?.name == "Arbitrage utilisateur") 7 else rank(it.second) }.thenBy { it.third })
            .firstOrNull()?.let { it.first to it.second } ?: (null to null)

    fun merge(group: List<RawActivityObservation>, preferFirst: Boolean = false): Activity {
        require(group.isNotEmpty())
        require(preferFirst || group.all {
            it.activity.sport==group.first().activity.sport &&
                it.activity.state==group.first().activity.state
        }) {"Seules des observations du même sport et du même état peuvent être fusionnées."}
        val first = group.first().activity
        // Only an existing canonical declaration or an explicit manual correction carries this choice.
        // A later import cannot invent it or refill a deliberately cleared association.
        val courseOwner = group.firstOrNull { raw -> raw.id.startsWith("canonical:") &&
            (raw.activity.fieldSources["course"]?.origin == Origin.MANUAL || raw.activity.course != null) }
        fun <T> selected(field:String, value:(Activity)->T?):Pair<T?,Source?> =
            if(preferFirst && value(first)!=null) value(first) to source(group.first(),field) else choose(group,field,value)
        val duration = selected("duration") { it.duration }
        val active = selected("activeDuration") { it.activeDuration }
        // A fusion cannot turn an interrupted observation into an attested continuous effort.
        val continuity = group.maxBy { when (it.activity.effortContinuity) {
            EffortContinuity.DATA_GAPS -> 3
            EffortContinuity.PAUSES_DECLARED -> 2
            EffortContinuity.PAR_DEFAULT -> 1
            EffortContinuity.CONTINUOUS -> 0
        } }
        val continuityValue = continuity.activity.effortContinuity
        val distance = selected("distanceM") { it.distanceM }
        val rpe = selected("rpe") { it.rpe }
        val carried = selected("carriedKg") { it.carriedKg }
        val notes = selected("notes") { it.notes }
        val conflicts = buildMap<String, List<Double>> {
            group.flatMap { it.activity.conflicts.entries }.forEach { (key, values) ->
                put(key, (get(key).orEmpty() + values).distinct())
            }
            val distances = group.mapNotNull { it.activity.distanceM }.distinct()
            if (distances.size > 1 && distances.max() - distances.min() > maxOf(250.0, distances.min() * 0.08)) put("distanceM", (get("distanceM").orEmpty() + distances).distinct())
            val activeDurations = group.mapNotNull { it.activity.activeDuration?.toDouble() }.distinct()
            if (activeDurations.size > 1 && activeDurations.max() - activeDurations.min() > maxOf(120.0, activeDurations.min() / 5)) put("activeDuration", activeDurations)
            val durations = group.mapNotNull { it.activity.duration?.toDouble() }.distinct()
            if (durations.size > 1 && durations.max() - durations.min() > maxOf(120.0, durations.min() / 5)) put("duration", (get("duration").orEmpty() + durations).distinct())
        }
        val fields = buildMap {
            // Les champs temporels sont repris de first ; leur provenance doit suivre leurs valeurs.
            first.fieldSources.filterKeys { it == "at" || it == "zone" }.forEach { (key, source) -> put(key, source) }
            courseOwner?.activity?.fieldSources?.get("course")?.let { put("course", it) }
            duration.second?.let { put("duration", it) }
            active.second?.let { put("activeDuration", it) }
            source(continuity, "effortContinuity")?.let { put("effortContinuity", it) }
            distance.second?.let { put("distanceM", it) }
            rpe.second?.let { put("rpe", it) }
            carried.second?.let { put("carriedKg", it) }
            notes.second?.let { put("notes", it) }
        }
        return first.copy(
            course = courseOwner?.activity?.course,
            duration = duration.first,
            activeDuration = active.first,
            effortContinuity = continuityValue,
            distanceM = distance.first,
            rpe = rpe.first,
            carriedKg = carried.first,
            notes = notes.first,
            sources = group.flatMap { it.activity.sources }.distinctBy { listOf(it.origin, it.name, it.recordId, it.at) },
            sets = group.flatMap { it.activity.sets }.distinctBy { it.id },
            rawObservationIds = group.flatMap { it.activity.rawObservationIds + it.id }.filterNot { it.startsWith("canonical:") }.toSet(),
            fieldSources = fields,
            reviewState = if (conflicts.isEmpty()) ReviewState.VERIFIED else ReviewState.TO_REVIEW,
            conflicts = conflicts,
        )
    }

    /** Applies an explicit human arbitration while retaining all original raw evidence. */
    fun resolveConflict(activity: Activity, field: String, value: Double, at: Long): Activity {
        require(value >= 0 && value in (activity.conflicts[field] ?: error("Conflit inconnu.")))
        val remaining=activity.conflicts-field
        val source=Source(Origin.MANUAL,"Arbitrage utilisateur",at=at)
        val resolved=when(field) {
            "distanceM" -> activity.copy(distanceM=value)
            "duration" -> activity.copy(duration=value.toLong())
            "activeDuration" -> activity.copy(activeDuration=value.toLong())
            else -> error("Champ de conflit non pris en charge.")
        }
        return resolved.copy(
            fieldSources=resolved.fieldSources+(field to source),
            sources=(resolved.sources+source).distinctBy {listOf(it.origin,it.name,it.recordId,it.at)},
            conflicts=remaining,
            reviewState=if(remaining.isEmpty()) ReviewState.VERIFIED else ReviewState.TO_REVIEW,
        )
    }
}
