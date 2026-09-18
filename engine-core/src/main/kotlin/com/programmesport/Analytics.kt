package com.programmesport

import kotlin.math.*

object Analytics {
    // At most 16,110 pairs per forecast, even for a large restored journal.
    const val MAX_PROJECTION_POINTS = 180

    fun weight(at: Long, observations: List<Observation>): WeightContext? {
        val o =
            observations
                .filter {
                    it.metric == "weight" &&
                        it.unit == "kg" &&
                        it.value > 0 &&
                        it.at <= at &&
                        at - it.at <= 30L * 86400000
                }
                .maxByOrNull { it.at } ?: return null
        return WeightContext(
            o.value,
            o.at,
            o.source.origin == Origin.ESTIMATED,
            if (at - o.at <= 7L * 86400000) "récente" else "ancienne (8 à 30 jours)",
        )
    }

    fun e1rm(r: SetResult): Double? {
        if (
            r.context != "normal" ||
                r.block != Block.MAIN ||
                r.techniqueOk != true ||
                r.rir == null ||
                r.rir!! > 2 ||
                r.reps !in 3..10
        )
            return null
        if (
            r.load.kind !in
                setOf(LoadKind.BAR_TOTAL, LoadKind.OBJECT, LoadKind.MACHINE, LoadKind.PAIR)
        )
            return null
        val kg = r.load.kg ?: return null
        return kg * (1 + r.reps!! / 30.0)
    }

    fun median(v: List<Double>) =
        v.sorted().let {
            if (it.size % 2 == 1) it[it.size / 2] else it[it.size / 2 - 1] / 2 + it[it.size / 2] / 2
        }

    fun forecast(points: List<Point>, target: Double, policy: Policy): Forecast? {
        val p =
            points
                .filter { it.observed && it.context == "normal" && it.value.isFinite() }
                .distinctBy { it.at }
                .sortedBy { it.at }
                .takeLast(MAX_PROJECTION_POINTS)
        if (
            !target.isFinite() ||
                p.size < policy.minProjectionPoints ||
                (p.last().at - p.first().at) / 86400000 < policy.minProjectionDays
        )
            return null
        val sign = if (target > p.last().value) 1 else -1
        val slopes =
            p.flatMapIndexed { i, a ->
                    p.drop(i + 1).map { b ->
                        sign * (b.value - a.value) / ((b.at - a.at) / 86400000.0)
                    }
                }
                .sorted()
        if (slopes.isEmpty() || slopes.any { !it.isFinite() }) return null
        fun quantile(q: Double) = slopes[(q * (slopes.size - 1)).roundToInt()]
        val low = quantile(.25)
        val mid = median(slopes)
        val high = quantile(.75)
        if (low <= 0 || mid <= 0 || high <= 0) return null
        val distance = abs(target - p.last().value)
        if (!distance.isFinite()) return null
        fun days(rate: Double) = ceil(distance / rate).toInt().coerceAtLeast(1)
        if (days(low) > policy.maxProjectionDays) return null
        return Forecast(
            days(low),
            days(mid),
            days(high),
            "Scénarios conditionnels en jours à partir du dernier point ; jusqu’à $MAX_PROJECTION_POINTS mesures comparables les plus récentes, médiane des pentes, quartiles, mêmes conditions et régularité. Ce ne sont ni des dates promises ni des intervalles de confiance.",
        )
    }
}

object Deduplication {
    fun sameSource(a: Activity, b: Activity) =
        a.sources.any { x ->
            x.recordId != null &&
                b.sources.any { y -> x.name == y.name && x.recordId == y.recordId }
        }

    fun candidates(a: Activity, history: List<Activity>) = history.filter {
        it.id != a.id &&
            it.sport == a.sport &&
            abs(it.at - a.at) <= 120000 &&
            it.duration != null &&
            a.duration != null &&
            abs(it.duration!! - a.duration!!) <= 120
    }
}
