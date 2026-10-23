package com.programmesport

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rejeu hors ligne des réponses publiques figées le 2026-10-20.
 * Aucun appel réseau. Les altitudes et les lieux viennent des fichiers, pas d'une estimation.
 */
class OpenDataReplayTest {
    @Test fun providerSwitchLeavesTheNamedForeignPointsOutsideFrance() {
        assertTrue(FranceCoverage.contains(45.90, 6.50))
        assertTrue(FranceCoverage.contains(42.80, 0.10))
        assertTrue(FranceCoverage.contains(48.8566, 2.3522))
        assertTrue(FranceCoverage.contains(44.70008, 6.867623))
        assertTrue(FranceCoverage.contains(44.66, 6.7827))
        assertFalse(FranceCoverage.contains(45.796, 6.968))
        assertFalse(FranceCoverage.contains(46.204, 6.143))
        assertFalse(FranceCoverage.contains(46.020, 7.749))
        assertFalse(FranceCoverage.contains(42.628, -0.107))
        assertFalse(FranceCoverage.contains(42.506, 1.521))
        assertFalse(FranceCoverage.contains(-43.734, 170.096))
    }

    @Test fun scenarioAReplaysCourmayeurAndZermattWithoutCallingIgn() {
        val courmayeur = copernicus("courmayeur.json", "courmayeur.hdr", "courmayeur.tile")
        val zermatt = copernicus("zermatt.json", "zermatt.hdr", "zermatt.tile")
        assertEquals(1202.5233154296875, courmayeur.zM!!, 0.02)
        assertEquals(1603.9134521484375, zermatt.zM!!, 0.02)
        assertTrue(courmayeur.sourceFr.contains("Copernicus_DSM_COG_10_N45_00_E006_00_DEM"))
        assertTrue(zermatt.sourceFr.contains("Copernicus_DSM_COG_10_N46_00_E007_00_DEM"))
        assertTrue(courmayeur.sourceFr.contains("Copernicus WorldDEM-30"))
        assertTrue(courmayeur.sourceFr.contains("https://doi.org/10.5270/ESA-c5d3d65"))
        assertTrue(courmayeur.sourceFr.contains("https://registry.opendata.aws/copernicus-dem/"))
        assertFalse(courmayeur.sourceFr.contains("IGN"))
        assertFalse(zermatt.sourceFr.contains("AWS Terrain"))
        assertFalse(courmayeur.toString().contains("45.796"))
    }

    @Test fun scenarioAKeepsIgnOnTheFrenchCellAndCopernicusAbroad() {
        val french = GeoPoint(45.90, 6.50)
        val italy = GeoPoint(45.796, 6.968)
        val swiss = GeoPoint(46.020, 7.749)
        val metaItaly = wrapper("courmayeur.json")
        val metaSwiss = wrapper("zermatt.json")
        val asked = ArrayList<String>()
        val cells = drive(listOf(french, italy, swiss)) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> {
                    assertEquals(listOf(0), ask.indexes)
                    ReliefReply.Ign(listOf(2012.0))
                }
                is ReliefAsk.Http -> {
                    asked += ask.id
                    val meta = if ("N45" in ask.url) metaItaly else metaSwiss
                    val bytes = if (ask.id.startsWith("hdr:")) bytes(if ("N45" in ask.url) "courmayeur.hdr" else "zermatt.hdr")
                    else bytes(if ("N45" in ask.url) "courmayeur.tile" else "zermatt.tile")
                    val modified = meta["header"]!!.jsonObject["lastModified"]!!.jsonPrimitive.content
                    ReliefReply.Http(ask.id, ReliefBlob(206, bytes, modified))
                }
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }
        assertEquals(2012.0, cells[0].zM!!, 0.001)
        assertTrue(cells[0].sourceFr.contains("IGN RGE ALTI"))
        assertFalse(cells[0].sourceFr.contains("Copernicus"))
        assertEquals(1202.5233154296875, cells[1].zM!!, 0.02)
        assertEquals(1603.9134521484375, cells[2].zM!!, 0.02)
        assertTrue(cells[1].sourceFr.contains("Copernicus WorldDEM-30"))
        assertTrue(cells[2].sourceFr.contains("Copernicus WorldDEM-30"))
        assertFalse(cells[1].sourceFr.contains("IGN"))
        assertTrue(asked.none { it.startsWith("terra:") })
        assertTrue(asked.none { it.contains("N45") && it.contains("E000") })
    }

    @Test fun scenarioBReplaysTorlaAndAndorra() {
        val torla = copernicus("torla.json", "torla.hdr", "torla.tile")
        val andorra = copernicus("andorra.json", "andorra.hdr", "andorra.tile")
        assertEquals(978.181884765625, torla.zM!!, 0.02)
        assertEquals(1009.7443237304688, andorra.zM!!, 0.02)
        assertTrue(torla.sourceFr.contains("N42_00_W001"))
        assertTrue(andorra.sourceFr.contains("N42_00_E001"))
        assertFalse(torla.sourceFr.contains("IGN"))
    }

    @Test fun scenarioCAndGReplayAorakiInTheSouthernHemisphere() {
        val cell = copernicus("aoraki.json", "aoraki.hdr", "aoraki.tile")
        assertEquals(747.8766479492188, cell.zM!!, 0.02)
        assertTrue(cell.sourceFr.contains("Copernicus_DSM_COG_10_S44_00_E170_00_DEM"))
        assertEquals("Copernicus_DSM_COG_10_S44_00_E170_00_DEM", CopernicusDem.key(-43.734, 170.096))
        val fallback = terrarium("terrarium-aoraki.json", "terrarium-aoraki.png")
        assertEquals(747.88671875, fallback.zM!!, 0.02)
        assertTrue(fallback.sourceFr.contains("AWS Terrain Tiles"))
        assertTrue(fallback.sourceFr.contains("Ce n'est pas Copernicus"))
        assertTrue(fallback.sourceFr.contains("nzlinz/lds-tile-qe.tif"))
    }

    @Test fun terrariumFallbackAtCourmayeurIsNotLabeledCopernicus() {
        val cell = terrarium("terrarium-courmayeur.json", "terrarium-courmayeur.png")
        assertEquals(1202.0078125, cell.zM!!, 0.02)
        assertTrue(cell.sourceFr.startsWith("AWS Terrain Tiles"))
        assertTrue(cell.sourceFr.contains("eudem/eudem_dem_5deg_n45e005.tif"))
        assertFalse(cell.sourceFr.contains("WorldDEM-30"))
    }

    @Test fun holesAndOutOfRangeValuesStayEmpty() {
        assertNull(CopernicusDem.keep(null))
        assertNull(CopernicusDem.keep(Double.NaN))
        assertNull(CopernicusDem.keep(Double.POSITIVE_INFINITY))
        assertNull(CopernicusDem.keep(-500.1))
        assertNull(CopernicusDem.keep(9000.1))
        assertEquals(-500.0, CopernicusDem.keep(-500.0)!!, 0.0)
        assertEquals(9000.0, CopernicusDem.keep(9000.0)!!, 0.0)
        val point = GeoPoint(45.796, 6.968)
        val missing = drive(listOf(point)) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> error("Hors France, l'IGN n'est pas interrogé")
                is ReliefAsk.Http -> ReliefReply.Http(ask.id, ReliefBlob(404, ByteArray(0)))
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }
        assertNull(missing.single().zM)
        assertTrue(missing.single().sourceFr.contains("Trou conservé"))
        assertTrue(missing.single().sourceFr.contains("Ce n'est pas une altitude zéro"))
        val french = GeoPoint(45.90, 6.50)
        var sawCopernicus = false
        val aberrant = drive(listOf(french)) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> ReliefReply.Ign(listOf(12_000.0))
                is ReliefAsk.Http -> {
                    if (ask.url.contains(CopernicusDem.HOST)) sawCopernicus = true
                    ReliefReply.Http(ask.id, ReliefBlob(404, ByteArray(0)))
                }
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }
        assertTrue(sawCopernicus)
        assertNull(aberrant.single().zM)
        assertFalse(aberrant.single().sourceFr.contains("12000"))
    }

    @Test fun aSeventhDegreeTileIsLeftAsAHole() {
        val points = (0 until 7).map { GeoPoint(10.0 + it, 1.2) }
        val headers = ArrayList<String>()
        val cells = drive(points) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> error("Ces points sont hors France")
                is ReliefAsk.Http -> {
                    if (ask.id.startsWith("hdr:")) headers += ask.id
                    ReliefReply.Http(ask.id, ReliefBlob(404, ByteArray(0)))
                }
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }
        assertEquals(6, headers.size)
        assertEquals(1, cells.count { "plafond de 6" in it.sourceFr })
        assertNull(cells.last().zM)
    }

    @Test fun placesReplayCourmayeurAndTorlaAndKeepTheAorakiFailure() {
        val courmayeur = OsmPlaces.parse(body("overpass2-courmayeur.json"), "2026-10-20")
        assertEquals(14, courmayeur.places.size)
        assertTrue(courmayeur.licenceFr.contains("ODbL"))
        assertTrue(courmayeur.licenceFr.contains("2026-10-20T17:43:18Z"))
        assertTrue(courmayeur.places.filter { it.kind == "WATER" }.all { it.waterFr == "Potabilité inconnue." })
        val shop = courmayeur.places.first { it.name == "Carrefour Express" }
        assertEquals("SUPPLY", shop.kind)
        val hours = courmayeur.places.first { it.name == "Carrefour Montagne" }
        assertTrue(hours.detailFr.contains("opening_hours"))
        assertTrue(hours.detailFr.contains("Ce n'est pas une disponibilité vérifiée"))
        assertFalse(shop.toString().contains("45.79"))
        val torla = OsmPlaces.parse(body("overpass2-torla.json"), "2026-10-20")
        val spring = torla.places.first { it.name == "Source cartographiée" }
        assertEquals("WATER", spring.kind)
        assertEquals("Potabilité inconnue.", spring.waterFr)
        assertTrue(spring.detailFr.contains("ne rend pas l'eau potable"))
        val shelter = torla.places.first { it.kind == "LODGING" }
        assertTrue(shelter.detailFr.contains("n'est pas une ouverture"))
        assertTrue(torla.places.any { it.name == "Peña dero Baste" && it.detailFr.contains("Difficulté non déduite") })
        val failure = wrapper("overpass2-aoraki.json")
        assertEquals(502, failure["fetch"]!!.jsonObject["status"]!!.jsonPrimitive.content.toInt())
        val raw = failure["fetch"]!!.jsonObject["error"]!!.jsonPrimitive.content
        val thrown = runCatching { OsmPlaces.parse(raw, "2026-10-20") }
        assertTrue(thrown.isFailure)
        val rules = OsmPlaces.parse(
            """
            {"osm3s":{"timestamp_osm_base":"2026-10-20T00:00:00Z","copyright":"ODbL"},"elements":[
              {"type":"node","lat":45.0,"lon":6.0,"tags":{"amenity":"drinking_water","drinking_water":"yes","name":"Oui"}},
              {"type":"node","lat":45.0,"lon":6.1,"tags":{"amenity":"drinking_water","drinking_water":"no","name":"Non"}}
            ]}
            """.trimIndent(),
            "2026-10-20",
        )
        assertEquals("Potabilité indiquée par le tag drinking_water=yes. À confirmer sur place.", rules.places[0].waterFr)
        assertEquals("Tag drinking_water=no : non indiqué comme potable.", rules.places[1].waterFr)
    }

    @Test fun scenarioCReplaysFujiAndTheGrandCanyon() {
        val fuji = copernicus("fuji.json", "fuji.hdr", "fuji.tile")
        val canyon = copernicus("canyon.json", "canyon.hdr", "canyon.tile")
        assertEquals(3767.584716796875, fuji.zM!!, 0.02)
        assertEquals(2106.521484375, canyon.zM!!, 0.02)
        assertTrue(fuji.sourceFr.contains("Copernicus_DSM_COG_10_N35_00_E138_00_DEM"))
        assertTrue(canyon.sourceFr.contains("Copernicus_DSM_COG_10_N36_00_W113_00_DEM"))
        assertFalse(fuji.sourceFr.contains("IGN"))
        assertFalse(canyon.sourceFr.contains("AWS Terrain"))
    }

    @Test fun scenarioGReplaysEachSideOfTheAntimeridianSeparately() {
        val west = copernicus("taveuni.json", "taveuni.hdr", "taveuni.tile")
        val east = copernicus("seam-east.json", "seam-east.hdr", "seam-east.tile")
        assertEquals(559.8683471679688, west.zM!!, 0.02)
        assertEquals(814.7804565429688, east.zM!!, 0.02)
        assertTrue(west.sourceFr.contains("S17_00_E179_00_DEM"))
        assertTrue(east.sourceFr.contains("S17_00_W180_00_DEM"))
        assertFalse(west.sourceFr.contains("W180"))
        assertFalse(east.sourceFr.contains("E179"))
        val ocean = wrapper("taveuni.json")["oceanInSameTile"]!!.jsonObject
        val zero = CopernicusDem.samples(bytes("taveuni.tile"), 1024, 1024, listOf(ocean.i("localX") to ocean.i("localY"))).single()
        assertEquals(0.0, zero!!, 0.0)
        val seam = OsmPlaces.decide(
            listOf(
                GeoPoint(wrapper("taveuni.json").d("lat"), wrapper("taveuni.json").d("lon")),
                GeoPoint(wrapper("seam-east.json").d("lat"), wrapper("seam-east.json").d("lon")),
            ),
        )
        assertTrue(seam is OsmPlaces.BoxDecision.Refused)
        assertTrue((seam as OsmPlaces.BoxDecision.Refused).messageFr.contains("antiméridien"))
    }

    @Test fun placesReplayAndorraFujiCanyonAndTheLaterAorakiReply() {
        val andorra = OsmPlaces.parse(body("overpass-andorra.json"), "2026-10-20")
        val font = andorra.places.first { it.name == "Font del Bosc Negre" }
        assertEquals("WATER", font.kind)
        assertEquals("Potabilité indiquée par le tag drinking_water=yes. À confirmer sur place.", font.waterFr)
        assertTrue(font.detailFr.contains("ne rend pas l'eau potable"))
        assertTrue(andorra.licenceFr.contains("2026-10-20T19:01:21Z"))
        assertTrue(andorra.licenceFr.contains("ODbL"))
        val fuji = OsmPlaces.parse(body("overpass-fuji.json"), "2026-10-20")
        val hut = fuji.places.first { it.name == "万年雪山荘" }
        assertEquals("LODGING", hut.kind)
        assertTrue(hut.detailFr.contains("n'est pas une ouverture"))
        assertTrue(fuji.places.first { it.name == "剣ヶ峰" }.detailFr.contains("Difficulté non déduite"))
        assertTrue(fuji.places.none { it.waterFr.contains("drinking_water=yes") })
        val canyon = OsmPlaces.parse(body("overpass-canyon.json"), "2026-10-20")
        assertTrue(canyon.places.any { it.name == "Burro Spring" && it.waterFr == "Potabilité inconnue." })
        assertTrue(canyon.places.any { it.kind == "WATER" && it.name == "Point d'eau cartographié" && it.waterFr == "Potabilité inconnue." })
        assertTrue(canyon.places.any { it.name == "O'Neill Butte" && it.detailFr.contains("Difficulté non déduite") })
        val aoraki = OsmPlaces.parse(body("overpass-aoraki-ok.json"), "2026-10-20")
        assertEquals(5, aoraki.places.size)
        assertTrue(aoraki.places.any { it.name == "Mount Ollivier" })
        assertTrue(aoraki.places.any { it.name == "Waihī Pass" && it.detailFr.contains("Difficulté non déduite") })
        assertTrue(aoraki.licenceFr.contains("2026-10-20T19:04:22Z"))
        val failed = wrapper("overpass-zermatt.json")
        assertEquals(502, failed["fetch"]!!.jsonObject["status"]!!.jsonPrimitive.content.toInt())
        assertTrue(runCatching { OsmPlaces.parse(failed["fetch"]!!.jsonObject["error"]!!.jsonPrimitive.content, "2026-10-20") }.isFailure)
        val retry = wrapper("overpass-zermatt-retry.json")
        assertEquals(0, retry["fetch"]!!.jsonObject["status"]!!.jsonPrimitive.content.toInt())
        assertTrue(retry["fetch"]!!.jsonObject["error"]!!.jsonPrimitive.content.contains("Timeout"))
    }

    @Test fun aSmallAbroadBoxIsQueryableAndTheAntimeridianIsRefused() {
        val ready = OsmPlaces.decide(listOf(GeoPoint(45.796, 6.968), GeoPoint(45.802, 6.975)))
        assertTrue(ready is OsmPlaces.BoxDecision.Ready)
        val box = (ready as OsmPlaces.BoxDecision.Ready).box
        val query = OsmPlaces.query(box)
        assertTrue(query.startsWith("[out:json][timeout:25];"))
        assertTrue(query.contains("out center 40;"))
        assertTrue(query.contains("drinking_water"))
        assertTrue(query.contains("alpine_hut"))
        assertFalse(query.contains("note"))
        assertTrue(OsmPlaces.url(box).startsWith("https://overpass-api.de/api/interpreter?data="))
        val wide = OsmPlaces.decide(listOf(GeoPoint(45.0, 6.0), GeoPoint(46.0, 7.0)))
        assertTrue(wide is OsmPlaces.BoxDecision.Refused)
        val seam = OsmPlaces.decide(listOf(GeoPoint(-43.73, 179.8), GeoPoint(-43.73, -179.8)))
        assertTrue(seam is OsmPlaces.BoxDecision.Refused)
        assertTrue((seam as OsmPlaces.BoxDecision.Refused).messageFr.contains("antiméridien"))
    }

    @Test fun hikingBetaReplaysTheShortLegsAndRejectsTheDisconnectedAorakiEnd() {
        val courmayeur = hike("brouter-hiking-courmayeur.json")
        val aoraki = hike("brouter-hiking-aoraki-short.json")
        assertEquals(1740.0, courmayeur.distanceM, 0.1)
        assertEquals(1581.0, aoraki.distanceM, 0.1)
        val enrichedBody=wrapper("brouter-hiking-courmayeur.json")["body"]!!.jsonPrimitive.content
            .replace("surface=asphalt", "surface=asphalt foot=yes sac_scale=mountain_hiking smoothness=bad")
        val enriched=BicycleRoutes.parseHiking(enrichedBody,request(courmayeur.points),1_762_000_000_000)
        assertTrue(enriched.terrain.any {it.hikingGrade=="mountain_hiking" && it.smoothness=="bad"})
        val forbiddenGate=enrichedBody.replace("estimated_crossing_class=3", "estimated_crossing_class=3 foot=no barrier=gate")
        assertTrue(runCatching {BicycleRoutes.parseHiking(forbiddenGate,request(courmayeur.points),1_762_000_000_000)}.isFailure)
        listOf(courmayeur, aoraki).forEach { route ->
            assertNull(route.ascentM)
            assertTrue(route.elevationProfile.isEmpty())
            assertTrue(route.points.all { it.elevation == null })
            assertTrue(route.source.contains("ODbL"))
            assertTrue(route.notes.any { "Altitude du profil non reprise" in it })
            assertTrue(route.notes.any { "hiking-beta" in it })
        }
        val torla = wrapper("brouter-hiking-torla.json")
        assertTrue(torla["body"]!!.jsonPrimitive.content.contains("brouter_hiking-beta_0"))
        val torlaRefused = runCatching { hike("brouter-hiking-torla.json") }
        assertTrue(torlaRefused.exceptionOrNull()?.message.orEmpty().contains("demi-tour"))
        val far = runCatching { hike("brouter-hiking-aoraki.json") }
        assertTrue(far.isFailure)
        assertFalse(far.exceptionOrNull()?.message.orEmpty().contains("invent"))
        val url = BicycleRoutes.hikingUrl(listOf(GeoPoint(45.796, 6.968), GeoPoint(45.802, 6.980)))
        assertTrue(url.contains("profile=hiking-beta"))
        assertFalse(Regex("profile=hiking(&|$)").containsMatchIn(url))
        assertTrue(url.startsWith("https://brouter.de/brouter?"))
    }

    @Test fun abroadOnFootUsesOneHikingProbeAndFranceKeepsTheIgnUrl() {
        val italy = listOf(GeoPoint(45.796, 6.968), GeoPoint(45.802, 6.980))
        val abroad = RouteVariantSearch.plan(request(italy), italy)
        assertFalse(abroad.pair)
        assertEquals(1, abroad.probes.size)
        assertTrue(abroad.probes.single().url.contains("profile=hiking-beta"))
        assertFalse(abroad.probes.single().url.contains("data.geopf.fr"))
        val france = listOf(GeoPoint(45.90, 6.50), GeoPoint(45.91, 6.52))
        val home = RouteVariantSearch.plan(request(france), france)
        assertTrue(home.probes.all { "data.geopf.fr" in it.url })
        assertTrue(home.probes.none { "hiking-beta" in it.url })
        val bike = RouteRequest(
            italy.first(),
            mode = RunMode.ROAD,
            travel = TravelMode.BIKE,
            speedKmh = 15.0,
            shape = RouteShape.POINT_TO_POINT,
            waypoints = listOf(RouteWaypoint("b", "Arrivée", italy.last())),
        )
        val cycling = RouteVariantSearch.plan(bike, italy)
        assertTrue(cycling.probes.single().url.contains("brouter.de"))
        assertFalse(cycling.probes.single().url.contains("hiking-beta"))
    }

    private fun copernicus(metaName: String, headerName: String, tileName: String): CellAltitude {
        val meta = wrapper(metaName)
        val lat = meta.d("lat")
        val lon = meta.d("lon")
        val key = meta["tileKey"]!!.jsonPrimitive.content
        assertFalse(FranceCoverage.contains(lat, lon))
        assertEquals(key, CopernicusDem.key(lat, lon))
        val index = CopernicusDem.readIndex(bytes(headerName))
        val location = checkNotNull(CopernicusDem.locate(index, lat, lon))
        assertEquals(meta.i("internalTile"), location.internal)
        assertEquals(meta.i("offset"), location.offset.toInt())
        assertEquals(meta.i("count"), location.count)
        val modified = meta["header"]!!.jsonObject["lastModified"]!!.jsonPrimitive.content
        val cells = drive(listOf(GeoPoint(lat, lon))) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> error("Hors France, l'IGN n'est pas interrogé")
                is ReliefAsk.Http -> {
                    val payload = if (ask.id.startsWith("hdr:")) {
                        assertEquals("bytes=0-${CopernicusDem.HEADER_BYTES}", ask.range)
                        assertEquals(CopernicusDem.url(key), ask.url)
                        bytes(headerName)
                    } else {
                        assertEquals("bytes=${location.offset}-${location.offset + location.count - 1}", ask.range)
                        bytes(tileName)
                    }
                    ReliefReply.Http(ask.id, ReliefBlob(206, payload, modified))
                }
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }
        val cell = cells.single()
        assertTrue(cell.sourceFr.contains(modified))
        assertTrue(cell.sourceFr.contains("lecture 2026-10-20"))
        return cell
    }

    private fun terrarium(metaName: String, pngName: String): CellAltitude {
        val meta = wrapper(metaName)
        val lat = meta.d("lat")
        val lon = meta.d("lon")
        val z = meta.i("z")
        val x = meta.i("x")
        val y = meta.i("y")
        val decode = meta["decode"]!!.jsonObject
        assertEquals(Triple(z, x, y), Terrarium.xyz(lat, lon, 12))
        assertEquals(
            decode.d("zM"),
            Terrarium.heightMeters(decode.i("r"), decode.i("g"), decode.i("b")),
            0.001,
        )
        val fetch = meta["fetch"]!!.jsonObject
        return drive(listOf(GeoPoint(lat, lon))) { ask ->
            when (ask) {
                is ReliefAsk.Ign -> error("Hors France, l'IGN n'est pas interrogé")
                is ReliefAsk.Http -> {
                    val blob = if (ask.id.startsWith("hdr:")) ReliefBlob(404, ByteArray(0))
                    else {
                        assertEquals(Terrarium.url(z, x, y), ask.url)
                        assertNull(ask.range)
                        ReliefBlob(200, bytes(pngName), fetch["lastModified"]!!.jsonPrimitive.content, fetch["imagery"]!!.jsonPrimitive.content)
                    }
                    ReliefReply.Http(ask.id, blob)
                }
                is ReliefAsk.Ready -> error("Réponse inattendue")
            }
        }.single()
    }

    private fun hike(name: String): RunningRoute {
        val meta = wrapper(name)
        val points = meta["lonlats"]!!.jsonPrimitive.content.split("|").map { token ->
            val (lon, lat) = token.split(",")
            GeoPoint(lat.toDouble(), lon.toDouble())
        }
        return BicycleRoutes.parseHiking(meta["body"]!!.jsonPrimitive.content, request(points), 1_762_000_000_000)
    }

    private fun request(points: List<GeoPoint>) = RouteRequest(
        points.first(),
        mode = RunMode.TRAIL,
        travel = TravelMode.WALK,
        shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("b", "Arrivée", points.last())),
    )

    private fun drive(points: List<GeoPoint>, answer: (ReliefAsk) -> ReliefReply): List<CellAltitude> {
        val machine = ReliefMachine(points, "2026-10-20")
        var reply: ReliefReply? = null
        while (true) {
            when (val ask = machine.step(reply)) {
                is ReliefAsk.Ready -> return ask.cells
                else -> reply = answer(ask)
            }
        }
    }

    private fun body(name: String) = wrapper(name)["body"]!!.jsonPrimitive.content

    private fun wrapper(name: String) = Codec.json.parseToJsonElement(text(name)).jsonObject

    private fun text(name: String) = bytes(name).toString(Charsets.UTF_8)

    private fun bytes(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/open-data/$name")) { name }.use { it.readBytes() }

    private fun kotlinx.serialization.json.JsonObject.d(key: String) = this[key]!!.jsonPrimitive.content.toDouble()

    private fun kotlinx.serialization.json.JsonObject.i(key: String) = this[key]!!.jsonPrimitive.content.toInt()
}
