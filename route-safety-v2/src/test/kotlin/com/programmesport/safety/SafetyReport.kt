package com.programmesport.safety

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import java.io.File

/** Résumés sur les données publiques : `tools/v2/harness.sh run com.programmesport.safety.SafetyReport`. JVM de développement. */
object SafetyReport {
    private fun fixture(path: String): String =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }.map { File(it, path) }.first { it.isFile }.readText()

    @JvmStatic
    fun main(args: Array<String>) {
        val engine = SegmentConfidence()
        fun show(title: String, input: () -> SegmentConfidence.Input) {
            input(); val t0 = System.nanoTime()
            val i = input(); val a = engine.assess(i)
            val ms = (System.nanoTime() - t0) / 1e6
            println("== $title — ${a.segments.size} segments, %.0f ms (lecture des données comprise)".format(ms))
            a.summaryFr.forEach { println("   $it") }
        }
        val legs = (0..4).map { fixture("connectors/src/test/resources/run52-public-trek/leg-$it.json") }
        show("Trek public IGN, marche") {
            val route = Trek.route(legs); val idx = RouteIndex(route)
            SegmentConfidence.Input(route, SafetyMode(TravelMode.WALK), legs.mapIndexed { k, t -> EvidenceSources.ign(t, idx.legs[k].startM, idx.legs[k].lengthM) })
        }
        val origin = GeoPoint(48.8674, 2.3637)
        val loop = fixture("engine-core/src/test/resources/brouter-public-long-loop.json")
        show("Boucle BRouter publique 210 km, vélo de route") {
            val route = BicycleRoutes.parse(loop, RouteRequest(origin, mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 100)
            SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE, RunMode.ROAD), listOf(EvidenceSources.brouter(loop, 0.0, RouteIndex(route).lengthM)))
        }
        val rejected = fixture("engine-core/src/test/resources/brouter-public-long-rejected.json")
        show("Tracé BRouter refusé par Work, vélo de route") {
            val pts = Trek.brouterPoints(rejected)
            val route = RunningRoute("r", "r", pts.first(), pts, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, travel = TravelMode.BIKE)
            SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE, RunMode.ROAD), listOf(EvidenceSources.brouter(rejected, 0.0, RouteIndex(route).lengthM)))
        }
    }
}
