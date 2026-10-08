package com.programmesport.export

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import com.programmesport.RouteMath
import com.programmesport.RouteShape
import com.programmesport.RouteWaypoint
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteExportTest {
    private val trek = PublicTrek.route
    private val at = 1_791_400_000_000L

    private fun gpx(route: RunningRoute = trek, options: ExportOptions = ExportOptions(exportedAtMillis = at)) =
        RouteExport.export(route, options).also { assertEquals(emptyList<String>(), GpxValidator.validate(it.text)) }

    @Test
    fun trekExportsAsValidGpxWithSeparateSegmentsAndWaypoints() {
        val result = gpx()
        val doc = GpxReader.read(result.text)
        assertEquals(5, doc.trackSegments.size)
        doc.trackSegments.zip(PublicTrek.legs).forEach { (out, leg) ->
            assertEquals(leg.size, out.size)
            out.zip(leg).forEach { (a, b) -> assertEquals(b.lat, a.lat, 1e-7); assertEquals(b.lon, a.lon, 1e-7) }
        }
        assertEquals(listOf("Ceillac", "Lac Miroir", "Lac Sainte-Anne", "Saint-Véran", "Ceillac"), doc.waypoints.map { it.name })
        assertEquals(trek.name, doc.name)
        assertEquals("2026-10-07T19:06:40Z", doc.time)
        assertEquals("aucune date de passage inventée", 0, doc.trackPointTimes)
        assertEquals("trek-guillestre-saint-veran.gpx", result.fileName)
        assertTrue(result.noticesFr.any { "5 tronçons séparés, sans raccord" in it })
        assertTrue(result.noticesFr.any { it.startsWith("Sans altitude") })
        assertTrue("sous le plafond d'import de Work (4 Mo)", result.bytes.size < GpxImport.MAX_BYTES)
    }

    @Test
    fun workGpxImportReadsTheExportBackIdentically() {
        val back = GpxImport.parse(gpx().bytes, 1).single()
        assertEquals(5, back.segments.size)
        assertEquals(trek.points.size, back.points.size)
        assertEquals(RouteMath.segments(trek).sumOf { s -> s.zipWithNext().sumOf { RouteMath.distance(it.first, it.second) } }, back.distanceM, 0.5)
        assertEquals(trek.name, back.name)
        assertFalse("un trek ouvert n'est pas refermé", back.closed)
    }

    @Test
    fun routeFlavourWritesOneRtePerLegNeverJoined() {
        val result = gpx(options = ExportOptions(ExportFormat.GPX_ROUTE))
        val doc = GpxReader.read(result.text)
        assertEquals(5, doc.routes.size)
        assertEquals(PublicTrek.legs.map { it.size }, doc.routes.map { it.size })
        assertEquals(5, GpxImport.parse(result.bytes, 1).size)
        assertTrue(result.noticesFr.any { "certains appareils n'importent que le premier" in it })
        assertNull("pas de date d'export demandée : aucune date", doc.time)
    }

    @Test
    fun elevationIsWrittenOnlyWhereItExists() {
        val legs = listOf(
            listOf(GeoPoint(45.0, 6.0, 1000.0), GeoPoint(45.001, 6.0, 1012.35), GeoPoint(45.002, 6.0)),
            listOf(GeoPoint(45.003, 6.001), GeoPoint(45.004, 6.001)),
        )
        val route = RunningRoute("e", "Relief partiel", legs[0][0], legs.flatten(), 500.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, closed = false, travel = TravelMode.WALK)
        val result = gpx(route)
        val doc = GpxReader.read(result.text)
        assertEquals(listOf(1000.0, 1012.4, null), doc.trackSegments[0].map { it.elevation })
        assertTrue(doc.trackSegments[1].all { it.elevation == null })
        assertTrue(result.noticesFr.any { it.startsWith("Altitude partielle : seuls 2 points sur 5") })
        val geo = RouteExport.export(route, ExportOptions(ExportFormat.GEOJSON)).text
        assertEquals(emptyList<String>(), GeoJsonValidator.validate(geo))
    }

    @Test
    fun namesWithXmlSpecialCharactersAndAccentsRoundTrip() {
        val name = "Col & <Lac> \"bleu\" l'été 🏔"
        val route = trek.copy(name = name, waypoints = listOf(RouteWaypoint("a", "Refuge \"Les <3> Ânes\" & co", trek.points[50])))
        val doc = GpxReader.read(gpx(route).text)
        assertEquals(name, doc.name)
        assertEquals("Refuge \"Les <3> Ânes\" & co", doc.waypoints.single().name)
        assertEquals("col-lac-bleu-l-ete.gpx", RouteExport.fileName(route, ExportFormat.GPX_TRACK))
        assertEquals("itineraire.geojson", RouteExport.fileName(route.copy(name = "🏔 ✨"), ExportFormat.GEOJSON))
    }

    @Test
    fun coordinatesNearGreenwichAreDecimalsNotScientificNotation() {
        val pts = listOf(GeoPoint(49.3, 0.0005), GeoPoint(49.301, -0.0009), GeoPoint(49.302, 0.0))
        val route = RunningRoute("g", "Méridien", pts[0], pts, 300.0, null, null, mode = RunMode.EASY, computedAt = 0, closed = false, imported = true)
        val text = gpx(route).text
        assertTrue(text, """lon="0.0005"""" in text && """lon="-0.0009"""" in text && """lon="0"""" in text)
        // Constat transmis à Work : avant 122a2bf, RouteMath.gpx écrivait Double.toString (« 5.0E-4 »),
        // que xsd:decimal refuse. Work a repris la correction ; le validateur juge les deux versions.
        val work = RouteMath.gpx(route)
        val workIssues = GpxValidator.validate(work)
        if ("E-4" in work) assertTrue(workIssues.any { "n'est pas un xsd:decimal" in it })
        else assertEquals(work, emptyList<String>(), workIssues)
    }

    @Test
    fun deviceLimitSimplifiesPerLegAndSaysByHowMuch() {
        val result = gpx(options = ExportOptions(maxPointsPerLeg = 500))
        val doc = GpxReader.read(result.text)
        assertTrue(doc.trackSegments.all { it.size <= 500 })
        doc.trackSegments.zip(PublicTrek.legs).forEach { (out, leg) ->
            assertEquals(leg.first().lat, out.first().lat, 1e-7); assertEquals(leg.last().lon, out.last().lon, 1e-7)
        }
        val error = result.stats.simplificationMaxErrorM!!
        assertTrue("écart mesuré $error m", error in 0.5..30.0)
        assertTrue(result.noticesFr.any { it.startsWith("Tracé allégé pour l'appareil : 5339 points ramenés à ${result.stats.pointsOut}") })
        assertEquals(5, GpxImport.parse(result.bytes, 1).single().segments.size)
    }

    @Test
    fun geoJsonKeepsLegsSeparateWithLonLatOrder() {
        val result = RouteExport.export(trek, ExportOptions(ExportFormat.GEOJSON, exportedAtMillis = at))
        assertEquals(emptyList<String>(), GeoJsonValidator.validate(result.text))
        val root = Json.parseToJsonElement(result.text).jsonObject
        val features = root["features"]!!.jsonArray
        val lines = features[0].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        assertEquals(5, lines.size)
        val first = lines[0].jsonArray[0].jsonArray
        assertEquals(PublicTrek.legs[0][0].lon, first[0].jsonPrimitive.content.toDouble(), 1e-7)
        assertEquals(PublicTrek.legs[0][0].lat, first[1].jsonPrimitive.content.toDouble(), 1e-7)
        assertEquals(6, features.size)
        assertEquals("true", features[0].jsonObject["properties"]!!.jsonObject["planned"]!!.jsonPrimitive.content)
        assertEquals("application/geo+json", result.mimeType)
    }

    @Test
    fun exportIsDeterministicAndReadsNoClock() {
        assertArrayEquals(gpx().bytes, gpx().bytes)
        assertArrayEquals(RouteExport.export(trek, ExportOptions(ExportFormat.GEOJSON)).bytes, RouteExport.export(trek, ExportOptions(ExportFormat.GEOJSON)).bytes)
    }

    @Test
    fun theValidatorCatchesRealDefects() {
        val ok = gpx().text
        fun bad(xml: String, expected: String) = assertTrue(GpxValidator.validate(xml).toString(), GpxValidator.validate(xml).any { expected in it })
        bad(ok.replace("<metadata>", "<trk><name>x</name></trk><metadata>"), "mal placé")
        bad(ok.replaceFirst(Regex("""lat="[0-9.]+""""), """lat="95""""), "hors bornes")
        bad(ok.replaceFirst(Regex("""lon="[0-9.]+""""), """lon="1.0E-4""""), "xsd:decimal")
        bad(ok.replace("xmlns=\"http://www.topografix.com/GPX/1/1\"", ""), "racine attendue")
        bad(ok.replace("version=\"1.1\"", "version=\"1.0\""), "1.1")
        bad("<!DOCTYPE gpx [<!ENTITY x SYSTEM 'file:///etc/passwd'>]>" + ok.substringAfter("?>"), "illisible")
        bad(ok.replace("<time>${RouteExport.isoUtc(at)}</time>", "<time>hier</time>"), "date")
        bad(ok.replace("<type>hiking</type>", "<type>hiking</type><type>x</type>"), "répété")
    }

    @Test
    fun onlyLocalHandoffsWithoutConditionsAreOffered() {
        val export = gpx()
        val registry = HandoffRegistry()
        assertEquals(listOf("system-share", "save-file"), registry.available(ExportFormat.GPX_TRACK).map { it.id })
        val share = registry.plan("system-share", export) as HandoffPlan.Share
        assertEquals("application/gpx+xml", share.mimeType); assertArrayEquals(export.bytes, share.bytes)
        // Une cible propriétaire hypothétique (définie ICI seulement, pour le test) reste retenue sans décision.
        val vendor = object : DeviceHandoff {
            override val id = "vendor-cloud"; override val labelFr = "Compte constructeur"
            override val accepts = setOf(ExportFormat.GPX_TRACK)
            override val requirements = setOf(HandoffRequirement.ACCOUNT, HandoffRequirement.NETWORK)
            override fun plan(export: ExportResult) = HandoffPlan.Save(export.fileName, export.mimeType, export.bytes)
        }
        val withVendor = HandoffRegistry(listOf(SystemShareHandoff, vendor))
        assertEquals(listOf("system-share"), withVendor.available(ExportFormat.GPX_TRACK).map { it.id })
        assertEquals(mapOf("vendor-cloud" to setOf(HandoffRequirement.ACCOUNT, HandoffRequirement.NETWORK)), withVendor.withheld())
        assertThrows(IllegalStateException::class.java) { withVendor.plan("vendor-cloud", export) }
        val half = HandoffRegistry(listOf(vendor), listOf(HandoffDecision(HandoffRequirement.ACCOUNT, "vendor-cloud", "2026-10-07", "test")))
        assertTrue("une seule des deux conditions décidée : toujours retenue", half.available(ExportFormat.GPX_TRACK).isEmpty())
    }

    @Test
    fun aRealCalculatedRouteFromWorkFixturesExportsToo() {
        val pts = (0..200).map { GeoPoint(48.85 + it * 0.0001, 2.35 + it * 0.00005, 35.0 + it * 0.1) }
        val loop = RunningRoute("l", "Boucle", pts.first(), pts, 2_500.0, 2_500.0, 900, ascentM = 20.0, mode = RunMode.ROAD, computedAt = at,
            travel = TravelMode.RUN, shape = RouteShape.GENERATED_LOOP)
        val doc = GpxReader.read(gpx(loop).text)
        assertEquals(1, doc.trackSegments.size)
        assertTrue(doc.trackSegments[0].all { it.elevation != null })
        assertTrue(gpx(loop).text.contains("<type>running</type>"))
    }
}
