package com.programmesport.safety

import com.programmesport.BicycleRoutes
import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.RouteMath
import com.programmesport.RouteRequest
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import com.programmesport.map.RouteIndex
import com.programmesport.safety.SegmentVerdict.ATYPICAL_OR_DIFFICULT
import com.programmesport.safety.SegmentVerdict.INCOMPATIBLE
import com.programmesport.safety.SegmentVerdict.INSUFFICIENT_DATA
import com.programmesport.safety.SegmentVerdict.LIKELY_SUITABLE
import com.programmesport.safety.SegmentVerdict.RESTRICTED
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Données PUBLIQUES réelles archivées par Work (IGN, BRouter/OSM) : aucune requête réseau. */
class SegmentConfidenceTest {
    private fun fixture(path: String): String =
        generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .map { File(it, path) }.first { it.isFile }.readText()

    private val origin = GeoPoint(48.8674, 2.3637)
    private val engine = SegmentConfidence()
    private val walk = SafetyMode(TravelMode.WALK)

    private fun km(a: RouteAssessment, v: SegmentVerdict) = (a.lengthByVerdict[v] ?: 0.0) / 1000

    @Test
    fun publicIgnLoopIsPlacedAndMostlyLikelyForWalking() {
        val text = fixture("engine-core/src/test/resources/ign-public-loop.json")
        val route = RouteMath.parseRoute(text, RouteRequest(origin, distanceM = 2500.0, seed = 8), 0)
        val length = RouteIndex(route).lengthM
        val ign = EvidenceSources.ign(text, 0.0, length)
        assertTrue("étapes IGN placées le long du tracé", ign.positional)
        val a = engine.assess(SegmentConfidence.Input(route, walk, listOf(ign)))
        assertEquals(GeometryStatus.VALID, a.geometry)
        assertEquals(1.0, a.coverage, 0.01)
        assertTrue(a.summaryFr.joinToString("\n"), km(a, LIKELY_SUITABLE) > km(a, INSUFFICIENT_DATA))
        assertEquals(0.0, km(a, RESTRICTED) + km(a, INCOMPATIBLE), 1e-9)
        // Le résumé de Work (RouteTerrain) est complet ici : il se place aussi et donne le même verdict.
        val terrain = EvidenceSources.terrain(route)
        assertTrue(terrain.positional)
        val b = engine.assess(SegmentConfidence.Input(route, walk, listOf(terrain)))
        assertEquals(km(a, LIKELY_SUITABLE), km(b, LIKELY_SUITABLE), 0.05)
        assertTrue(a.summaryFr.last() == RouteAssessment.DISCLAIMER_FR)
    }

    @Test
    fun theRealTrekIsGeometricallyValidButItsTrailsAreNotGuaranteed() {
        val legs = (0..4).map { fixture("connectors/src/test/resources/run52-public-trek/leg-$it.json") }
        val route = com.programmesport.safety.Trek.route(legs)
        val index = RouteIndex(route)
        val sources = legs.mapIndexed { i, t -> EvidenceSources.ign(t, index.legs[i].startM, index.legs[i].lengthM) }
        assertTrue(sources.all { it.positional })
        val a = engine.assess(SegmentConfidence.Input(route, walk, sources))
        // Géométrie valide, mais les raccords réels de 0,24 et 3,42 m ne sont pas prouvés.
        assertEquals(GeometryStatus.UNPROVEN_JUNCTION, a.geometry)
        assertEquals(2, a.junctionGapsM.size)
        // Sentiers sans échelle de difficulté ni relief : « données insuffisantes », jamais « adapté ».
        val trails = a.segments.filter { s -> s.reasons.any { it.code == "ign_trail" } }
        assertTrue(trails.isNotEmpty())
        assertTrue(trails.all { it.verdict == INSUFFICIENT_DATA })
        assertTrue(trails.all { s -> s.reasons.any { it.code == "ign_trail_grade" } })
        assertTrue("chemins et routes : probablement adaptés", km(a, LIKELY_SUITABLE) > 5)
        assertTrue(a.summaryFr.any { "raccord" in it })
        assertTrue(a.summaryFr.joinToString("\n"), a.summaryFr.any { it.startsWith("Incertain surtout à cause de : sentier") })
    }

    @Test
    fun publicBrouterLoopDependsOnTheMode() {
        val text = fixture("engine-core/src/test/resources/brouter-public-long-loop.json")
        val route = BicycleRoutes.parse(text, RouteRequest(origin, mode = RunMode.ROAD, distanceM = 200000.0, travel = TravelMode.BIKE, speedKmh = 20.0), 100)
        val osm = EvidenceSources.brouter(text, 0.0, RouteIndex(route).lengthM)
        assertTrue(osm.positional)
        assertTrue("altitudes BRouter : ${osm.elevations.size}", osm.elevations.size > 1000)
        val bike = engine.assess(SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE, RunMode.ROAD), listOf(osm)))
        // Work accepte ce tracé vélo : aucune interdiction vélo n'y est trouvée non plus.
        assertEquals(0.0, km(bike, RESTRICTED), 1e-9)
        assertTrue("trafic élevé estimé : ${km(bike, ATYPICAL_OR_DIFFICULT)} km", km(bike, ATYPICAL_OR_DIFFICULT) > 1)
        assertTrue(bike.segments.any { s -> s.reasons.any { it.code == "osm_traffic" } })
        // Le même tracé à pied : les pistes « foot=no » deviennent interdites (la source le dit).
        val onFoot = engine.assess(SegmentConfidence.Input(route, walk, listOf(osm)))
        assertTrue(km(onFoot, RESTRICTED) > 1)
        assertTrue(onFoot.segments.filter { it.verdict == RESTRICTED }.all { s -> s.reasons.any { it.code == "osm_foot_no" } })
    }

    @Test
    fun theRouteWorkRejectsShowsWhereAndWhy() {
        // Work refuse ce tracé réel (franchissement bicycle=no) sans dire où : ici on le localise.
        val text = fixture("engine-core/src/test/resources/brouter-public-long-rejected.json")
        val points = com.programmesport.safety.Trek.brouterPoints(text)
        val route = RunningRoute("r", "r", points.first(), points, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, travel = TravelMode.BIKE)
        val osm = EvidenceSources.brouter(text, 0.0, RouteIndex(route).lengthM)
        val a = engine.assess(SegmentConfidence.Input(route, SafetyMode(TravelMode.BIKE, RunMode.ROAD), listOf(osm)))
        val bad = a.segments.filter { it.verdict == RESTRICTED || it.verdict == INCOMPATIBLE }
        assertTrue(bad.isNotEmpty())
        assertTrue(bad.any { s -> s.reasons.any { it.code == "osm_bicycle_no" } })
        assertTrue(a.summaryFr.joinToString("\n"), a.summaryFr.any { "Interdit" in it && "km 139" in it })
    }

    @Test
    fun anImportedTraceWithoutDataIsNeverCalledSuitable() {
        val pts = (0..40).map { GeoPoint(45.0 + it * 0.0005, 6.0) }
        val route = RunningRoute("gpx", "Import", pts.first(), pts, 0.0, null, null, mode = RunMode.TRAIL, computedAt = 0, imported = true, travel = TravelMode.WALK)
        val a = engine.assess(SegmentConfidence.Input(route, walk))
        assertEquals(listOf(INSUFFICIENT_DATA), a.segments.map { it.verdict }.distinct())
        assertEquals(0.0, a.coverage, 1e-9)
        assertTrue(a.summaryFr.any { "données insuffisantes pour garantir" in it })
        // Une carte hors ligne IGN qui longe le tracé apporte nature et accès, annoncés comme une inférence.
        val road = OfflineMapFeature("t1", OfflineMapLayer.ROADS, "LineString", listOf(pts.take(21).map { GeoPoint(it.lat, it.lon + 0.00003) }),
            MapBounds(5.999, 44.999, 6.001, 45.011), nature = "Chemin", access = "Libre")
        val off = EvidenceSources.offlineRoads(route, listOf(road))
        val b = engine.assess(SegmentConfidence.Input(route, walk, listOf(off)))
        assertTrue(km(b, LIKELY_SUITABLE) > 0.9)
        assertTrue(km(b, INSUFFICIENT_DATA) > 0.9)
        assertTrue(b.segments.first().sources == setOf(EvidenceSource.OFFLINE_MAP))
    }

    @Test
    fun workTerrainWithAMissingStepCannotBePlaced() {
        // L'IGN omet du résumé les étapes sans nature : la somme ne retrouve plus la longueur.
        val text = fixture("engine-core/src/test/resources/ign-public-loop.json")
        val route = RouteMath.parseRoute(text, RouteRequest(origin, distanceM = 2500.0, seed = 8), 0)
        val holed = route.copy(terrain = route.terrain.drop(3))
        val t = EvidenceSources.terrain(holed)
        assertFalse(t.positional)
        val a = engine.assess(SegmentConfidence.Input(holed, walk, listOf(t)))
        assertFalse(a.positional)
        assertEquals(listOf(INSUFFICIENT_DATA), a.segments.map { it.verdict }.distinct())
        assertTrue(a.summaryFr.any { "pas pu être placée" in it })
    }

    @Test
    fun rulesAreExplainableAndModeSpecific() {
        fun v(tags: Map<String, String>, mode: SafetyMode) = engine.verdictOf(SegmentRules.evaluate(tags, EvidenceSource.OSM, mode))
        val run = SafetyMode(TravelMode.RUN, RunMode.TRAIL); val road = SafetyMode(TravelMode.RUN, RunMode.ROAD)
        val bike = SafetyMode(TravelMode.BIKE); val roadBike = SafetyMode(TravelMode.BIKE, RunMode.ROAD)
        val path = mapOf("highway" to "path")
        assertEquals(LIKELY_SUITABLE, v(path, walk))
        assertEquals(ATYPICAL_OR_DIFFICULT, v(path, road))
        assertEquals(ATYPICAL_OR_DIFFICULT, v(path + ("sac_scale" to "alpine_hiking"), walk))
        assertEquals(INCOMPATIBLE, v(path + ("sac_scale" to "alpine_hiking"), run))
        assertEquals(INCOMPATIBLE, v(path + ("sac_scale" to "difficult_alpine_hiking"), walk))
        assertEquals(INCOMPATIBLE, v(mapOf("highway" to "via_ferrata"), walk))
        assertEquals(INCOMPATIBLE, v(mapOf("highway" to "steps"), bike))
        assertEquals(LIKELY_SUITABLE, v(mapOf("highway" to "steps"), walk))
        assertEquals(RESTRICTED, v(mapOf("highway" to "track", "access" to "private"), walk))
        assertEquals("le mode précis prime", LIKELY_SUITABLE, v(mapOf("highway" to "track", "access" to "no", "foot" to "yes"), walk))
        assertEquals(INSUFFICIENT_DATA, v(mapOf("highway" to "primary"), walk))
        assertEquals(ATYPICAL_OR_DIFFICULT, v(mapOf("highway" to "primary", "sidewalk" to "no"), walk))
        assertEquals(LIKELY_SUITABLE, v(mapOf("highway" to "primary", "sidewalk" to "both"), walk))
        assertEquals(INCOMPATIBLE, v(mapOf("highway" to "track", "smoothness" to "impassable"), walk))
        assertEquals(ATYPICAL_OR_DIFFICULT, v(mapOf("highway" to "track", "ford" to "yes"), walk))
        assertEquals(ATYPICAL_OR_DIFFICULT, v(mapOf("highway" to "track", "surface" to "gravel"), roadBike))
        assertEquals(INCOMPATIBLE, v(path + ("bicycle" to "yes") + ("mtb:scale" to "3"), bike))
        assertEquals(INCOMPATIBLE, v(mapOf("highway" to "motorway"), bike))
        assertEquals("rien de connu → incertain", INSUFFICIENT_DATA, v(emptyMap(), walk))
        // Pente : seuils par mode ; issue d'un modèle de relief, elle ne rend jamais « incompatible » à elle seule.
        assertEquals(ATYPICAL_OR_DIFFICULT, SegmentRules.slope(SlopeStats(28.0, 10.0, 25.0), run).single().impact)
        assertEquals(null, SegmentRules.slope(SlopeStats(28.0, 10.0, 25.0), walk).single().impact)
        assertEquals(ATYPICAL_OR_DIFFICULT, SegmentRules.slope(SlopeStats(45.0, 10.0, 25.0), roadBike).single().impact)
        // Aucun libellé ne promet la sécurité.
        SegmentVerdict.entries.forEach { assertFalse(it.labelFr, Regex("sûr|sécuris|garanti", RegexOption.IGNORE_CASE).containsMatchIn(it.labelFr)) }
    }

    /** Recette Galaxy 0.46 (Outdoor) : une pente raide de 150 m ne rend pas « difficile » un tracé de 5 km entier. */
    @Test
    fun aSteepPitchIsLocatedNotSpreadOverTheWholeRoute() {
        // DÉMONSTRATION : 0,0005° ≈ 55,6 m ; plat, puis +60 m sur 3 pas (≈ 36 %), puis plat.
        val pts = (0..90).map { k -> GeoPoint(45.0 + k * 0.0005, 6.0, 1000.0 + when { k < 40 -> 0.0; k < 43 -> (k - 39) * 20.0; else -> 60.0 }) }
        val route = RunningRoute("s", "s", pts.first(), pts, 0.0, null, null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val a = engine.assess(SegmentConfidence.Input(route, walk))
        val steep = a.segments.filter { it.verdict == ATYPICAL_OR_DIFFICULT }
        assertEquals(1, steep.size)
        assertTrue("la portion raide est située : ${steep.single().fromM}–${steep.single().toM}", steep.single().lengthM < 400 && steep.single().fromM > 1900)
        assertTrue("le reste n'est pas déclaré difficile", (a.lengthByVerdict[INSUFFICIENT_DATA] ?: 0.0) > 4000)
    }

    @Test
    fun userFeedbackIsAppliedWhereItWasMadeAndNeverOverridesTheSource() {
        val pts = (0..60).map { GeoPoint(45.0 + it * 0.0005, 6.0) }
        val route = RunningRoute("f", "f", pts.first(), pts, 0.0, null, null, mode = RunMode.TRAIL, computedAt = 0, travel = TravelMode.WALK)
        val src = EvidenceSources.Placed(listOf(
            SegmentEvidence(0.0, 1500.0, EvidenceSource.OSM, mapOf("highway" to "path")),
            SegmentEvidence(1500.0, RouteIndex(route).lengthM, EvidenceSource.OSM, mapOf("highway" to "track", "access" to "private")),
        ), positional = true)
        val day = 86_400_000L
        val closed = SegmentFeedback("c1", pts.subList(10, 20), FeedbackKind.CLOSED, TravelMode.WALK, 100 * day, "Éboulement")
        val easier = SegmentFeedback("e1", pts.subList(40, 50), FeedbackKind.EASIER_THAN_SHOWN, TravelMode.WALK, 100 * day)
        val elsewhere = SegmentFeedback("x", listOf(GeoPoint(46.0, 7.0), GeoPoint(46.001, 7.0)), FeedbackKind.CLOSED, null, 100 * day)
        val a = engine.assess(SegmentConfidence.Input(route, walk, listOf(src), listOf(closed, easier, elsewhere), nowMillis = 120 * day))
        val at = { d: Double -> a.segments.first { d >= it.fromM && d < it.toM } }
        assertEquals(RESTRICTED, at(800.0).verdict)
        assertTrue(at(800.0).reasons.any { it.source == EvidenceSource.USER && "Éboulement" in it.textFr })
        assertEquals(LIKELY_SUITABLE, at(300.0).verdict)
        assertEquals("la restriction de la source reste", RESTRICTED, at(2500.0).verdict)
        assertTrue(at(2500.0).reasons.any { it.code == "user_easier" })
        // Un passage sans difficulté (même mode, récent) lève l'incertitude d'un tracé sans données…
        val bare = route.copy(id = "b")
        val ok = SegmentFeedback("ok", pts.subList(0, 30), FeedbackKind.PASSED_OK, TravelMode.WALK, 100 * day)
        val b = engine.assess(SegmentConfidence.Input(bare, walk, feedback = listOf(ok), nowMillis = 120 * day))
        assertEquals(LIKELY_SUITABLE, b.segments.first().verdict)
        // …mais pas s'il est ancien (> 1 an) : il reste affiché, sans valeur de preuve.
        val c = engine.assess(SegmentConfidence.Input(bare, walk, feedback = listOf(ok), nowMillis = 600 * day))
        assertEquals(INSUFFICIENT_DATA, c.segments.first().verdict)
        assertTrue(c.segments.first().reasons.any { "ancien" in it.textFr })
        assertFalse(closed.toString().contains("45."))
        val store = InMemoryFeedbackStore().apply { add(closed); add(ok); remove("ok") }
        assertEquals(listOf("c1"), store.all().map { it.id })
        assertNotNull(engine.locate(RouteIndex(route), closed))
    }
}
