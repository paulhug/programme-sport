package com.programmesport.navigation.work

import com.programmesport.OutdoorLocationFix
import com.programmesport.OutdoorLocationPermission
import com.programmesport.OutdoorProgress
import com.programmesport.OutdoorProgressReason
import com.programmesport.map.RouteIndex
import com.programmesport.navigation.PublicTrek
import com.programmesport.navigation.RouteNavigator
import com.programmesport.navigation.TrackSimulator
import com.programmesport.navigation.TrackStatus
import kotlin.math.abs

/**
 * Comparaison sur les MÊMES positions simulées du trek public : `OutdoorProgress` de Work (sans
 * état, prudent) et `RouteNavigator` (continuité). Lancé par tools/v2/compat/run_compat.sh.
 */
object OutdoorProgressComparison {
    @JvmStatic
    fun main(args: Array<String>) {
        val route = PublicTrek.route
        val index = RouteIndex(route)
        for ((label, noise, acc) in listOf(Triple("GPS correct σ4 ±8", 4.0, 8.0), Triple("GPS médiocre σ12 ±20", 12.0, 20.0))) {
            val samples = TrackSimulator(index, 7).walk(1.3, 5.0, noise, acc)
            val nav = RouteNavigator(route, index = index)
            val reasons = mutableMapOf<OutdoorProgressReason, Int>()
            var workRemaining = 0; var workNext = 0; val workErr = mutableListOf<Double>()
            var mineProgress = 0; var mineRemaining = 0; val mineErr = mutableListOf<Double>()
            var adapterReliable = 0; var adapterRemaining = 0; var adapterNext = 0
            var t0 = 0L; var t1 = 0L
            samples.forEach { s ->
                val fix = OutdoorLocationFix(s.fix.point, s.fix.accuracyM, s.fix.monotonicNanos!!)
                var a = System.nanoTime()
                val w = OutdoorProgress.calculate(route, fix, fix.elapsedRealtimeNanos, OutdoorLocationPermission.PRECISE)
                t0 += System.nanoTime() - a
                reasons.merge(w.reason, 1, Int::plus)
                if (w.reliable) { workErr += abs(w.progressM!! - s.trueAlongM); if (w.remainingM != null) workRemaining++; if (w.nextWaypoint != null) workNext++ }
                a = System.nanoTime()
                val st = nav.update(fix.toPositionFix(OutdoorLocationPermission.PRECISE))
                t1 += System.nanoTime() - a
                val shown = st.toOutdoorRouteProgress(route, fix.accuracyM)
                if (shown.reliable) adapterReliable++
                if (shown.remainingM != null) adapterRemaining++
                if (shown.nextWaypoint != null) adapterNext++
                if (st.status == TrackStatus.ON_ROUTE || st.status == TrackStatus.DRIFTING) { mineProgress++; mineErr += abs(st.progressM - s.trueAlongM); mineRemaining++ }
            }
            val n = samples.size.toDouble()
            fun pct(x: Int) = "%.1f %%".format(100 * x / n)
            fun p99(e: List<Double>) = if (e.isEmpty()) "—" else "%.1f m".format(e.sorted()[(e.size * 0.99).toInt()])
            println("== $label, ${samples.size} positions simulées ==")
            println("Work OutdoorProgress : progression fiable ${pct(reasons[OutdoorProgressReason.RELIABLE] ?: 0)} (p99 ${p99(workErr)}), " +
                "distance restante connue ${pct(workRemaining)}, prochaine étape connue ${pct(workNext)}, raisons $reasons, ${"%.0f".format(t0 / n / 1000)} µs/position")
            println("Claude RouteNavigator : progression ${pct(mineProgress)} (p99 ${p99(mineErr)}), ${"%.0f".format(t1 / n / 1000)} µs/position ; " +
                "via l'adaptateur (règles Work : raccords > 0,01 m non prouvés) : fiable ${pct(adapterReliable)}, distance restante ${pct(adapterRemaining)}, prochaine étape ${pct(adapterNext)}")
        }
        val gaps = index.legs.zipWithNext { a, b -> RouteIndex.haversine(a.points.last(), b.points.first()) }
        println("Jonctions réelles entre tronçons du trek (m) : ${gaps.map { "%.2f".format(it) }} — tout écart > 0,01 m est un raccord non prouvé (règle Work, reprise par Claude)")
    }
}
