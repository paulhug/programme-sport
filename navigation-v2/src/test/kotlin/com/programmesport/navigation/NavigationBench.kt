package com.programmesport.navigation

import com.programmesport.map.RouteIndex
import kotlin.math.abs

/**
 * Mesures du moteur sur le trek public réel (JVM de développement, pas un téléphone) :
 * `tools/v2/harness.sh run com.programmesport.navigation.NavigationBench`.
 */
object NavigationBench {
    @JvmStatic
    fun main(args: Array<String>) {
        val route = PublicTrek.route
        val index = RouteIndex(route)
        for ((label, noise, acc, interval) in listOf(
            Quad("GPS correct (σ 4 m, ±8 m, 5 s)", 4.0, 8.0, 5.0),
            Quad("GPS médiocre (σ 12 m, ±20 m, 5 s)", 12.0, 20.0, 5.0),
            Quad("GPS rare (σ 6 m, ±10 m, 30 s)", 6.0, 10.0, 30.0),
        )) {
            // Robustesse : 20 graines, pire cas et événements parasites.
            var worstMax = 0.0; var worstP99 = 0.0; var parasites = 0
            for (seed in 1..20) {
                val sm = TrackSimulator(index, seed).walk(1.3, interval, noise, acc)
                val nv = RouteNavigator(route, index = index)
                val e = sm.map { abs(nv.update(it.fix).let { st -> parasites += st.events.count { ev -> ev is NavigationEvent.Relocated || ev == NavigationEvent.LeftRoute }; st.progressM } - it.trueAlongM) }.sorted()
                worstMax = maxOf(worstMax, e.last()); worstP99 = maxOf(worstP99, e[(e.size * 0.99).toInt()])
            }
            println("$label, 20 graines : pire p99 ${"%.1f".format(worstP99)} m, pire max ${"%.1f".format(worstMax)} m, événements parasites $parasites")
            val samples = TrackSimulator(index).walk(1.3, interval, noise, acc)
            val nav = RouteNavigator(route, index = index)
            val errors = mutableListOf<Double>()
            var on = 0
            val t0 = System.nanoTime()
            samples.forEach { s ->
                val st = nav.update(s.fix)
                errors += abs(st.progressM - s.trueAlongM)
                if (st.status == TrackStatus.ON_ROUTE) on++
            }
            val ns = (System.nanoTime() - t0) / samples.size
            val sorted = errors.sorted()
            val worst = errors.indices.maxBy { errors[it] }
            println("$label : ${samples.size} positions, sur le tracé ${"%.2f".format(100.0 * on / samples.size)} %, " +
                "erreur de progression médiane ${"%.1f".format(sorted[sorted.size / 2])} m, p99 ${"%.1f".format(sorted[(sorted.size * 0.99).toInt()])} m, " +
                "max ${"%.1f".format(sorted.last())} m (à ${samples[worst].trueAlongM.toInt()} m), " +
                "fin ${nav.state.progressM.toInt()}/${index.lengthM.toInt()} m, ${ns / 1000.0} µs/position, étapes ${nav.waypoints.map { it.distanceM?.toInt() }}")
        }
    }

    data class Quad(val label: String, val noise: Double, val acc: Double, val interval: Double)
}
