package com.programmesport.experience.outdoor

import com.programmesport.Activity
import com.programmesport.EffortContinuity
import com.programmesport.GeoPoint
import com.programmesport.MapBounds
import com.programmesport.OfflineMapFeature
import com.programmesport.OfflineMapLayer
import com.programmesport.Origin
import com.programmesport.OutdoorJournal
import com.programmesport.ReviewState
import com.programmesport.RouteMath
import com.programmesport.RouteTerrain
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.Source
import com.programmesport.TravelMode
import com.programmesport.EncryptedBackup
import com.programmesport.outing.OutingPersistence
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Moteurs N5, N6 et N9. Données synthétiques, aucun relief inventé pour combler un trou. */
class OutdoorUniverse2027Test {
    @Test fun fiveDaysCanBeOrganisedWithoutInventingADayOrAnActivity() {
        val created = Expedition2027.create("Tour du lac", ExpeditionKind.TREK, 5, 1_000)
        val exp = (created as ExpeditionResult.Ok).expedition
        assertEquals(5, exp.days.size)
        val offers = (1..5).map { RouteOffer("route-$it", "Étape $it", it * 1000.0, if (it == 3) null else 120.0) }
        val proposal = Expedition2027.propose(exp, offers, 2_000)
        val next = (proposal.result as ExpeditionResult.Ok).expedition
        assertEquals(listOf("route-1", "route-2", "route-3", "route-4", "route-5"), next.days.map { it.routeId })
        assertTrue(next.days.all { it.stops.isEmpty() && it.status == DayStatus.PLANNED && it.activityId == null })
        assertTrue(proposal.statementFr.contains("Aucune activité sportive n'est créée"))
        assertTrue(proposal.statementFr.contains("Aucun hébergement"))
        assertTrue(proposal.statementFr.contains("n'est pas une longueur"))
        val moved = (Expedition2027.moveDay(next, next.days[4].id, -1, 3_000) as ExpeditionResult.Ok).expedition
        assertEquals("route-5", moved.days[3].routeId)
        val dated = (Expedition2027.setDate(moved, moved.days[0].id, "2027-07-02", 4_000) as ExpeditionResult.Ok).expedition
        assertTrue(Expedition2027.setDate(dated, dated.days[0].id, "mardi", 4_000) is ExpeditionResult.Rejected)
        val withStop = (Expedition2027.addStop(dated, dated.days[1].id, StopKind.BIVOUAC, "Camp choisi", "déclaré par moi", 5_000) as ExpeditionResult.Ok).expedition
        assertEquals(1, withStop.days[1].stops.size)
        val started = (Expedition2027.setStatus(withStop, withStop.days[0].id, DayStatus.STARTED, 6_000) as ExpeditionResult.Ok).expedition
        val done = (Expedition2027.setStatus(started, started.days[2].id, DayStatus.DONE, 6_000) as ExpeditionResult.Ok).expedition
        val stopped = (Expedition2027.setStatus(done, done.days[3].id, DayStatus.INTERRUPTED, 6_000) as ExpeditionResult.Ok).expedition
        val skipped = (Expedition2027.setStatus(stopped, stopped.days[4].id, DayStatus.SKIPPED, 6_000) as ExpeditionResult.Ok).expedition
        assertEquals(
            listOf(DayStatus.STARTED, DayStatus.PLANNED, DayStatus.DONE, DayStatus.INTERRUPTED, DayStatus.SKIPPED),
            skipped.days.map { it.status },
        )
    }

    @Test fun aMissingRouteIsNotRebuiltAndDurationKeepsItsProvenance() {
        val route = routeOf("avec-relief", points(45.2, 6.2, 12, 1000), emptyList()).copy(
            durationEstimateSeconds = 5400,
            ascentM = 240.0,
            notes = listOf("Dénivelé estimé à partir du relief IGN ; les petites variations peuvent être lissées.", "Durée indicative de marche : base indicative de 4 km/h, plus 1 min par 10 m de montée."),
            terrain = listOf(RouteTerrain("sentier", 800.0, hikingGrade = "T2")),
        )
        val facts = Expedition2027.facts(route, OfflineHint.ABSENT)
        assertTrue(facts.ascentFr.contains("240"))
        assertTrue(facts.provenanceFr.contains("Durée indicative de marche"))
        assertTrue(facts.durationFr.contains("pas une durée certaine"))
        assertTrue(facts.terrainFr.single().contains("T2"))
        assertTrue(facts.offlineFr.contains("Pas de paquet"))
        val missing = Expedition2027.facts(null, OfflineHint.FAILED)
        assertTrue(missing.distanceFr.contains("pas recréé"))
        assertTrue(missing.offlineFr.contains("Rien n'est déclaré prêt"))
        val created = (Expedition2027.create("Vide", ExpeditionKind.RANDONNEE, 1, 1) as ExpeditionResult.Ok).expedition
        val book = Expedition2027.roadbook(created, emptyMap()) { OfflineHint.ABSENT }
        assertTrue(book.introFr.contains("Aucune liaison géographique"))
        assertTrue(book.days.single().lines.any { it.contains("Aucun parcours associé") })
    }

    @Test fun aProfileHoleIsNotASurfaceAndNoAltitudeIsInvented() {
        val left = points(45.0, 6.0, 8, 1500)
        val right = points(45.0004, 6.0, 8, 1600)
        val route = routeOf("troue", left + right, listOf(left, emptyList(), right))
        val model = Terrain2027.build(listOf(TerrainInput("j1", "Journée 1", route)))
        assertFalse(model.surface)
        assertTrue(model.parts.single().trace.size >= 2)
        assertTrue(model.triangles.none { triangle ->
            val groups = listOf(triangle.a, triangle.b, triangle.c).map { model.vertices[it].group }.filter { it > 0 }.distinct()
            groups.size > 1
        })
        val known = (left + right).filter { it.elevation != null }.map { Triple(it.lat, it.lon, it.elevation) }.toSet()
        assertTrue(model.vertices.all { Triple(it.lat, it.lon, it.zM) in known })
        assertTrue(model.explanationFr.contains("GPS"))
    }

    @Test fun contoursCanFormASurfaceAndABareLineCannot() {
        val contours = (0 until 8).map { row ->
            val lat = 45.0 + row * 0.00045
            SourcedContour("c$row", 1000.0 + row * 15, (0 until 10).map { col -> GeoPoint(lat, 6.0 + col * 0.00055) }, "Courbe de test")
        }
        val surface = Terrain2027.build(emptyList(), contours)
        assertTrue(surface.explanationFr, surface.surface)
        assertTrue(surface.vertices.all { vertex -> contours.any { it.altitudeM == vertex.zM } })
        val line = Terrain2027.build(listOf(TerrainInput("j", "Ligne", routeOf("ligne", points(45.0, 6.0, 40, 900), emptyList()))))
        assertFalse(line.surface)
        assertTrue(line.vertices.isNotEmpty())
        val flat = Terrain2027.build(listOf(TerrainInput("j", "Sans", routeOf("plat", points(45.1, 6.0, 6, null), emptyList()))))
        assertTrue(flat.vertices.isEmpty())
        assertTrue(Terrain2027.plan(listOf(TerrainInput("j", "Sans", routeOf("plat", points(45.1, 6.0, 6, null), emptyList())))).parts.single().lines.isNotEmpty())
    }

    @Test fun colsAndValleysComeFromReceivedReliefAndALargeRouteStaysBounded() {
        val col = elevations(listOf(1000, 1200, 1400, 1200, 1000, 1300, 1550))
        val colModel = Terrain2027.build(listOf(TerrainInput("c", "Col", col)))
        assertTrue(colModel.features.any { it.kind == TerrainFeatureKind.COL })
        val valleyZ = listOf(1500, 1400, 1000, 1004, 1001, 1006, 1002, 1380, 1520)
        val valley = Terrain2027.build(listOf(TerrainInput("v", "Vallée", elevations(valleyZ))))
        assertTrue(valley.features.any { it.kind == TerrainFeatureKind.VALLEY })
        val plain = Terrain2027.build(listOf(TerrainInput("p", "Montée", elevations(listOf(200, 280, 360, 440, 520, 600, 680)))))
        assertTrue(plain.features.none { it.kind == TerrainFeatureKind.COL || it.kind == TerrainFeatureKind.VALLEY })
        val many = points(46.0, 7.0, 20_000, 500)
        val big = Terrain2027.build(listOf(TerrainInput("long", "Long", routeOf("long", many, emptyList()))))
        assertTrue(big.vertices.size <= Terrain2027.MAX_VERTICES)
        val source = many.map { Triple(it.lat, it.lon, it.elevation) }.toSet()
        assertTrue(big.vertices.all { Triple(it.lat, it.lon, it.zM) in source })
        val marker = Terrain2027.nearest(big, "long", 1_000.0)
        assertNotNull(marker)
        val yawA = Terrain2027.project(big, TerrainCamera(yawDeg = 0.0))
        val yawB = Terrain2027.project(big, TerrainCamera(yawDeg = 90.0))
        assertTrue(yawA.zip(yawB).any { (a, b) -> kotlin.math.abs(a.x - b.x) > 0.01 })
    }

    @Test fun decimateKeepsARealColSample() {
        val samples = (0 until 400).map { index ->
            val z = if (index == 200) 800.0 else 1000.0 + index
            ProfileSample(index * 20.0, z, GeoPoint(45.0, 6.0 + index * 0.0001, z), 0)
        }
        val kept = Terrain2027.decimate(samples, 24)
        assertEquals(800.0, kept.minOf { it.elevationM }, 0.0)
        assertTrue(kept.all { sample -> samples.any { it.point == sample.point && it.elevationM == sample.elevationM } })
    }

    @Test fun theNotebookDoesNotCopyARouteOrDeleteTheOuting() {
        val activity = outdoorActivity("outdoor-trace-1", "Col du matin")
        val adventure = (AdventureBook2027.remember(activity, setOf("trace-1"), "exp-1", "day-1") as AdventureResult.Ok).adventure
        assertEquals("trace-1", adventure.traceId)
        assertNull(AdventureBook2027.traceId(activity, emptySet()))
        val noted = (AdventureBook2027.addNote(adventure, "Barrière fermée observée", NoteAnchor(NoteAnchorKind.PLACE, label = "passage nord"), 10) as AdventureResult.Ok).adventure
        val pictured = (AdventureBook2027.addPhoto(noted, "Refuge, de mémoire", 11) as AdventureResult.Ok).adventure
        val removedPhoto = AdventureBook2027.deletePhoto(pictured, pictured.photos.single().id)
        assertEquals(activity.id, removedPhoto.activityId)
        assertEquals("trace-1", removedPhoto.traceId)
        assertTrue(removedPhoto.photos.isEmpty())
        val removedNote = AdventureBook2027.deleteNote(removedPhoto, removedPhoto.notes.single().id)
        assertTrue(removedNote.notes.isEmpty())
        assertEquals("trace-1", removedNote.traceId)
        val scene = AdventureBook2027.timeline(listOf(activity), listOf(removedNote), setOf("trace-1"), emptyList())
        assertEquals(1, scene.lived.size)
        assertTrue(scene.lived.single().tracePresent)
        val absent = AdventureBook2027.view(scene.lived.single().copy(tracePresent = false), listOf(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.1, 6.1))))
        assertNull(absent.geometry)
        assertTrue(absent.messageFr.contains("pas recréé") || absent.messageFr.contains("Trace absente") || scene.lived.single().detailFr.contains("disponible"))
        val present = AdventureBook2027.view(scene.lived.single(), listOf(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.01))))
        assertEquals(1, present.geometry?.size)
    }

    @Test fun aPlannedExpeditionIsNotALivedAdventure() {
        val exp = (Expedition2027.create("Semaine", ExpeditionKind.VELO, 2, 1) as ExpeditionResult.Ok).expedition
        val scene = AdventureBook2027.timeline(emptyList(), emptyList(), emptySet(), listOf(exp))
        assertTrue(scene.lived.isEmpty())
        assertTrue(scene.plannedFr.single().contains("seulement planifiée"))
        val orphan = Adventure(id = "adv1", activityId = "outdoor-parti", traceId = "parti", title = "Ancien souvenir", lived = true, notes = listOf(
            AdventureNote("n1", "encore là", NoteAnchor(NoteAnchorKind.ADVENTURE), 1, 1),
        ))
        val kept = AdventureBook2027.timeline(emptyList(), listOf(orphan), emptySet(), emptyList())
        assertEquals(1, kept.lived.size)
        assertFalse(kept.lived.single().tracePresent)
        assertNull(AdventureBook2027.livedGeometry(false, listOf(listOf(GeoPoint(1.0, 2.0), GeoPoint(1.1, 2.1)))))
    }

    @Test fun theUniverseSurvivesReopenUndoAndRefusesASilentOverwrite() {
        val memory = MemoryPersistence()
        val store = OutdoorUniverseStore(memory)
        val exp = (Expedition2027.create("Persistée", ExpeditionKind.RANDONNEE, 2, 10) as ExpeditionResult.Ok).expedition
        store.saveExpedition(exp)
        val renamed = (Expedition2027.rename(exp, "Nouveau nom", 11) as ExpeditionResult.Ok).expedition
        store.saveExpedition(renamed)
        assertEquals("Nouveau nom", OutdoorUniverseStore(memory).index().expeditions.single().name)
        assertEquals("Persistée", store.undoExpedition(exp.id)!!.name)
        val photo = byteArrayOf(1, 2, 3, 4, 5)
        store.savePhoto("abcdef12", photo)
        assertTrue(store.photo("abcdef12")!!.contentEquals(photo))
        val exported = store.exportEncrypted("phrase-secrete".toCharArray())
        store.saveExpedition(renamed)
        val conflict = store.restoreEncrypted(exported, "phrase-secrete".toCharArray())
        assertTrue(conflict.conflicts.isNotEmpty())
        assertEquals("Nouveau nom", store.index().expeditions.single().name)
        val elsewhere = OutdoorUniverseStore(MemoryPersistence())
        val restored = elsewhere.restoreEncrypted(exported, "phrase-secrete".toCharArray())
        assertTrue(restored.added >= 1)
        assertEquals("Persistée", elsewhere.index().expeditions.single().name)
        assertTrue(runCatching { elsewhere.restoreEncrypted(exported, "mauvais-mot-de".toCharArray()) }.isFailure)
        assertEquals(1, elsewhere.index().expeditions.size)
        memory.importAbsent("xu-e-legacylegacyleg", listOf("2|expedition|1", "{}"))
        val index = store.index()
        assertTrue(index.unreadable >= 1)
        assertTrue(memory.lines("xu-e-legacylegacyleg").first().startsWith("2|"))
        store.deletePhoto("abcdef12")
        assertNull(store.photo("abcdef12"))
        assertNotNull(store.index().expeditions.single())
    }

    @Test fun aPortableRestoreNeverCountsEmptyOrMisidentifiedDocumentsAndRejectsDuplicatesBeforeWriting() {
        val source=MemoryPersistence();val store=OutdoorUniverseStore(source)
        val exp=(Expedition2027.create("Identité conservée",ExpeditionKind.TREK,1,10) as ExpeditionResult.Ok).expedition
        store.saveExpedition(exp)
        val password="SYNTHETIC-phrase".toCharArray()
        val exported=store.exportEncrypted(password)
        val parsed=Json.parseToJsonElement(EncryptedBackup.decrypt(exported,password).decodeToString()).jsonObject
        val doc=parsed.getValue("documents").jsonArray.single()
        fun archive(documents:List<kotlinx.serialization.json.JsonElement>):ByteArray = EncryptedBackup.encrypt(
            kotlinx.serialization.json.JsonObject(parsed+("documents" to kotlinx.serialization.json.JsonArray(documents))).toString().toByteArray(),password)
        val target=MemoryPersistence();val restored=OutdoorUniverseStore(target)
        assertTrue(runCatching {restored.restoreEncrypted(archive(listOf(doc,doc)),password)}.isFailure)
        assertTrue(target.ids().isEmpty())
        val wrongId=kotlinx.serialization.json.JsonObject(doc.jsonObject+("id" to kotlinx.serialization.json.JsonPrimitive("xu-e-otheridentity")))
        val empty=kotlinx.serialization.json.JsonObject(doc.jsonObject+("lines" to kotlinx.serialization.json.JsonArray(emptyList())))
        for(invalid in listOf(wrongId,empty)) {
            val result=restored.restoreEncrypted(archive(listOf(invalid)),password)
            assertEquals(0,result.added);assertEquals(1,result.conflicts.size)
            assertTrue(target.ids().isEmpty())
        }
        assertEquals(1,restored.restoreEncrypted(exported,password).added)
        assertEquals(exp,restored.index().expeditions.single())
        assertEquals(1,restored.restoreEncrypted(exported,password).unchanged)
    }

    @Test fun aRecordedOutingMovesTheDayWithoutCreatingAnActivityOrRevivingASkip() {
        val created = (Expedition2027.create("États", ExpeditionKind.RANDONNEE, 2, 1) as ExpeditionResult.Ok).expedition
        val day = created.days[0].id
        val started = (Expedition2027.observe(created, day, OutingSignal.RECORDING, false, 2) as ExpeditionResult.Ok).expedition
        assertEquals(DayStatus.STARTED, started.days[0].status)
        assertNull(started.days[0].activityId)
        val paused = Expedition2027.observe(started, day, OutingSignal.PAUSED, false, 3) as ExpeditionResult.Ok
        assertTrue(paused.expedition === started)
        val interrupted = (Expedition2027.observe(started, day, OutingSignal.INTERRUPTED, false, 4) as ExpeditionResult.Ok).expedition
        assertEquals(DayStatus.INTERRUPTED, interrupted.days[0].status)
        val done = (Expedition2027.observe(interrupted, day, OutingSignal.TERMINAL, false, 5) as ExpeditionResult.Ok).expedition
        assertEquals(DayStatus.DONE, done.days[0].status)
        val fromJournal = (Expedition2027.observe(created, day, OutingSignal.ABSENT, true, 6) as ExpeditionResult.Ok).expedition
        assertEquals(DayStatus.DONE, fromJournal.days[0].status)
        assertNull(fromJournal.days[0].activityId)
        val absent = Expedition2027.observe(started, day, OutingSignal.ABSENT, false, 7) as ExpeditionResult.Ok
        assertTrue(absent.expedition === started)
        val skipped = (Expedition2027.setStatus(started, day, DayStatus.SKIPPED, 8) as ExpeditionResult.Ok).expedition
        val sticky = Expedition2027.observe(skipped, day, OutingSignal.RECORDING, true, 9) as ExpeditionResult.Ok
        assertTrue(sticky.expedition === skipped)
        assertEquals(DayStatus.SKIPPED, sticky.expedition.days[0].status)
    }

    @Test fun aCorridorGridKeepsHolesAndDoesNotBridgeAMultipartGap() {
        val left = (0 until 8).map { GeoPoint(45.0 + it * 0.0003, 6.0) }
        val right = (0 until 8).map { GeoPoint(46.0 + it * 0.0003, 7.0) }
        val split = routeOf("split", left + right, emptyList()).copy(points = left + right, segments = listOf(left, right))
        val placed = AltitudeCorridor2027.probes(split)
        assertTrue(placed.isNotEmpty())
        assertTrue(placed.none { it.lat in 45.2..45.8 })
        val attached = (Expedition2027.attachRoute(
            (Expedition2027.create("Longue", ExpeditionKind.TREK, 1, 1) as ExpeditionResult.Ok).expedition,
            "ignored",
            split.id,
            2,
        ))
        assertTrue(attached is ExpeditionResult.Rejected || (attached as? ExpeditionResult.Ok)?.expedition?.days?.single()?.routeId == null)
        val created = (Expedition2027.create("Longue", ExpeditionKind.TREK, 1, 1) as ExpeditionResult.Ok).expedition
        val linked = (Expedition2027.attachRoute(created, created.days.single().id, split.id, 2) as ExpeditionResult.Ok).expedition
        assertEquals(split.id, linked.days.single().routeId)
        assertFalse(linked.toString().contains("45.0"))
        val dense = (0 until 20_000).map { GeoPoint(45.0 + it * 0.00002, 6.0) }
        val longRoute = routeOf("dense", dense, emptyList())
        val probes = AltitudeCorridor2027.probes(longRoute)
        assertTrue(probes.size in 1..AltitudeCorridor2027.MAX_PROBES)
        val memory = MemoryPersistence()
        val store = OfflineAltitudeStore(memory)
        val longProbes = AltitudeCorridor2027.probes(longRoute)
        val refused = AltitudeCorridor2027.record(longRoute, longProbes, List(longProbes.size) { null }, store, 3)
        assertTrue(refused.contains("Aucune altitude"))
        assertNull(store.read(longRoute.id))
        val splitProbes = AltitudeCorridor2027.probes(split)
        val kept = AltitudeCorridor2027.record(split, splitProbes, splitProbes.mapIndexed { index, _ -> if (index % 3 == 0) null else 1400.0 + index }, store, 4, AltitudeCorridor2027.layout(split).stepM)
        assertTrue(kept.contains("manquantes"))
        val grid = checkNotNull(store.read(split.id))
        assertTrue(grid.holes > 0)
        assertEquals(split.id, grid.routeId)
        assertNull(AltitudeCorridor2027.matching(split.copy(points = split.points.dropLast(1) + GeoPoint(44.2, 5.2)), grid))
        assertNotNull(AltitudeCorridor2027.matching(split, grid))
        val sourced = AltitudeCorridor2027.sourced(grid)
        assertTrue(sourced.all { sample -> grid.samples.any { it.zM == sample.zM } })
        val model = Terrain2027.build(listOf(TerrainInput(linked.days.single().id, "Jour", split)), sourced = sourced, sourcedHoles = grid.holes)
        assertTrue(model.explanationFr.contains("sans interpolation") || model.explanationFr.contains("zones inconnues") || model.explanationFr.contains("manquantes"))
        assertTrue(model.vertices.map { it.zM }.all { z -> sourced.any { it.zM == z } || split.points.any { it.elevation == z } })
        assertTrue(model.vertices.size <= Terrain2027.MAX_VERTICES)
        assertTrue(model.triangles.size <= Terrain2027.MAX_TRIANGLES)
        assertNull(AdventureBook2027.livedGeometry(false, listOf(listOf(GeoPoint(45.0, 6.0), GeoPoint(45.1, 6.1)))))
    }

    @Test fun aSourcedCorridorMeshesOnceAndAnOldInstallStaysEmpty() {
        val origin = GeoPoint(45.0, 6.0)
        val sourced = (0 until 720).map { index ->
            val along = RouteMath.destination(origin, (index / 4) * 80.0, 90.0)
            val point = RouteMath.destination(along, (index % 4) * 80.0, 0.0)
            SourcedAltitude(point.lat, point.lon, 800.0 + (index % 11) * 3.0, AltitudeCorridor2027.SOURCE_FR)
        }
        val route = routeOf("corridor", listOf(origin, RouteMath.destination(origin, 14_000.0, 90.0)), emptyList())
        val started = System.nanoTime()
        val model = Terrain2027.build(listOf(TerrainInput("j", "Journée", route)), sourced = sourced, sourcedHoles = 2)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertTrue("maille $elapsedMs ms", elapsedMs < 2_000)
        assertTrue(model.surface)
        assertTrue(model.vertices.size <= Terrain2027.MAX_VERTICES)
        assertTrue(model.triangles.size <= Terrain2027.MAX_TRIANGLES)
        assertTrue(model.explanationFr.contains("zones inconnues") || model.explanationFr.contains("manquantes"))
        val hole = sourced.filterIndexed { index, _ -> index != 7 }
        val opened = Terrain2027.build(listOf(TerrainInput("j", "Journée", route)), sourced = hole, sourcedHoles = 1)
        assertFalse(opened.vertices.any { it.lat == sourced[7].lat && it.lon == sourced[7].lon })
        assertTrue(opened.vertices.map { it.zM }.all { z -> hole.any { kotlin.math.abs(it.zM - z) < 0.001 } })
        val memory = MemoryPersistence()
        assertTrue(OutdoorUniverseStore(memory).index().expeditions.isEmpty())
        assertNull(OfflineAltitudeStore(MemoryPersistence()).read("ancien"))
        memory.importAbsent(AltitudeCorridor2027.fileId("illisible"), listOf("pas-une-grille"))
        assertNull(OfflineAltitudeStore(memory).read("illisible"))
        val exp = (Expedition2027.create("Ancienne", ExpeditionKind.VELO, 1, 1) as ExpeditionResult.Ok).expedition
        val universe = OutdoorUniverseStore(memory)
        universe.saveExpedition(exp)
        val grid = AltitudeCorridor2027.grid("secret", "tampon", listOf(AltitudeProbe(48.111, 2.222, 0.0, 40.0)), listOf(1234.0), 9, 80.0)
        OfflineAltitudeStore(memory).save(grid)
        val bytes = universe.exportEncrypted("phrase-secrete-2".toCharArray())
        val plain = String(EncryptedBackup.decrypt(bytes, "phrase-secrete-2".toCharArray()), Charsets.UTF_8)
        assertFalse(plain.contains("48.111"))
        assertFalse(plain.contains("2.222"))
        assertFalse(plain.contains("GPSLatitude"))
        val elsewhere = MemoryPersistence()
        OutdoorUniverseStore(elsewhere).restoreEncrypted(bytes, "phrase-secrete-2".toCharArray())
        assertEquals(exp.name, OutdoorUniverseStore(elsewhere).index().expeditions.single().name)
        assertNull(OfflineAltitudeStore(elsewhere).read("secret"))
        assertEquals(1234.0, OfflineAltitudeStore(memory).read("secret")!!.samples.single().zM!!, 0.001)
        val undone = universe.undoExpedition(exp.id)
        assertNull(undone)
        val facts = Expedition2027.facts(route, OfflineHint.CURRENT, 3)
        assertTrue(facts.sectionsFr.contains("3 portion"))
        assertTrue(facts.sectionsFr.contains("contrôleur"))
        val book = Expedition2027.roadbook(
            (Expedition2027.attachRoute(exp, exp.days.single().id, route.id, 2) as ExpeditionResult.Ok).expedition,
            mapOf(route.id to route),
            { 3 },
            { OfflineHint.CURRENT },
        )
        assertTrue(book.introFr.contains("sans réseau"))
        assertTrue(book.days.single().lines.any { it.contains("3 portion") })
    }

    @Test fun anAuthenticIgnCorridorIsReplayedOfflineWithoutInventingAltitude() {
        val text = requireNotNull(javaClass.getResourceAsStream("/altitude/ign-rge-alti-corridor-leg0.json")).use { it.readBytes().toString(Charsets.UTF_8) }
        val root = Json.parseToJsonElement(text).jsonObject
        assertEquals("Licence Ouverte 2.0", root.getValue("licence").jsonPrimitive.content)
        assertEquals("2026-10-20T14:55:09Z", root.getValue("fetchedAt").jsonPrimitive.content)
        assertEquals(200, root.getValue("httpStatus").jsonPrimitive.int)
        assertEquals("data.geopf.fr", root.getValue("host").jsonPrimitive.content)
        assertEquals("/altimetrie/1.0/calcul/alti/rest/elevation.json", root.getValue("path").jsonPrimitive.content)
        assertEquals("ign_rge_alti_wld", root.getValue("resource").jsonPrimitive.content)
        assertEquals(1, root.getValue("calls").jsonPrimitive.int)
        assertFalse(root.getValue("keySent").jsonPrimitive.boolean)
        assertTrue(root.getValue("routeFile").jsonPrimitive.content.endsWith("run52-public-trek/leg-0.json"))
        val lons = root.getValue("requestedLons").jsonArray.map { it.jsonPrimitive.double }
        val lats = root.getValue("requestedLats").jsonArray.map { it.jsonPrimitive.double }
        val along = root.getValue("alongM").jsonArray.map { it.jsonPrimitive.double }
        val offset = root.getValue("offsetM").jsonArray.map { it.jsonPrimitive.double }
        val body = root.getValue("body").jsonPrimitive.content
        assertEquals(12, lons.size)
        val parsed = checkNotNull(RouteMath.parseSourcedElevations(body, lons.size))
        assertEquals(1024.43, parsed.first()!!, 0.001)
        assertEquals(1030.6, parsed.last()!!, 0.001)
        assertTrue(parsed.all { it != null && it in 1000.0..1100.0 })
        val probes = lons.indices.map { index -> AltitudeProbe(lats[index], lons[index], along[index], offset[index]) }
        val grid = AltitudeCorridor2027.grid("leg0-extrait", "fixture", probes, parsed, 1_760_972_109_000)
        assertEquals(0, grid.holes)
        assertEquals(12, grid.known)
        assertTrue(grid.samples.zip(parsed).all { (sample, z) -> sample.zM == z })
        assertTrue(grid.sourceFr.contains("Licence Ouverte"))
        val withHole = parsed.mapIndexed { index, z -> if (index == 2) null else z }
        val holed = AltitudeCorridor2027.grid("leg0-extrait", "fixture", probes, withHole, 1_760_972_109_000)
        assertNull(holed.samples[2].zM)
        val sourced = AltitudeCorridor2027.sourced(holed)
        assertEquals(11, sourced.size)
        assertTrue(sourced.none { kotlin.math.abs(it.zM - 1009.19) < 0.001 })
        val route = routeOf("leg0-extrait", listOf(GeoPoint(lats[1], lons[1]), GeoPoint(lats.last(), lons.last())), emptyList())
        val model = Terrain2027.build(listOf(TerrainInput("jour", "Extrait", route)), sourced = sourced, sourcedHoles = holed.holes)
        val allowed = sourced.map { it.zM }
        assertTrue(model.vertices.isNotEmpty())
        assertTrue(model.vertices.all { vertex -> allowed.any { kotlin.math.abs(it - vertex.zM) < 0.001 } })
        assertTrue(model.vertices.none { kotlin.math.abs(it.zM - 1009.19) < 0.001 })
        assertTrue(model.triangles.all { it.a in model.vertices.indices && it.b in model.vertices.indices && it.c in model.vertices.indices })
        assertTrue(model.explanationFr.contains("zones inconnues"))
        assertTrue(model.explanationFr.contains("sans interpolation"))
        assertTrue(model.vertices.size <= Terrain2027.MAX_VERTICES)
    }

    @Test fun aChangedMiddlePointRetiresTheGridAndALongTripStaysOrganisable() {
        val points = listOf(GeoPoint(45.0, 6.0), GeoPoint(45.2, 6.2), GeoPoint(45.4, 6.4))
        val route = routeOf("alpin", points, emptyList())
        val moved = route.copy(points = listOf(points[0], GeoPoint(45.25, 6.25), points[2]))
        assertTrue(AltitudeCorridor2027.stamp(route) != AltitudeCorridor2027.stamp(moved))
        val grid = AltitudeCorridor2027.grid(route.id, AltitudeCorridor2027.stamp(route), listOf(AltitudeProbe(45.0, 6.0, 0.0, 40.0)), listOf(1000.0), 1)
        assertNull(AltitudeCorridor2027.matching(moved, grid))
        assertNotNull(AltitudeCorridor2027.matching(route, grid))
        val month = Expedition2027.create("Grand tour", ExpeditionKind.TREK, 28, 1)
        assertTrue(month is ExpeditionResult.Ok)
        assertEquals(28, (month as ExpeditionResult.Ok).expedition.days.size)
        assertTrue(Expedition2027.create("Trop", ExpeditionKind.TREK, Expedition2027.MAX_DAYS + 1, 1) is ExpeditionResult.Rejected)
        val exp = month.expedition
        val rest = (Expedition2027.setRole(exp, exp.days[6].id, DayRole.REST, 2) as ExpeditionResult.Ok).expedition
        val proposal = Expedition2027.propose(rest, listOf(RouteOffer("r1", "Etape", 10_000.0, 400.0)), 3)
        val organised = (proposal.result as ExpeditionResult.Ok).expedition
        assertNull(organised.days[6].routeId)
        assertEquals("r1", organised.days[0].routeId)
        assertTrue(proposal.statementFr.contains("ne suffisent pas"))
        assertTrue(Expedition2027.suggestions(ExpeditionKind.TREK).isNotEmpty())
        assertTrue(exp.gear.isEmpty())
        val packed = (Expedition2027.addGear(exp, GearSlot.WATER, "Gourde", 4) as ExpeditionResult.Ok).expedition
        assertEquals(1, packed.gear.size)
        val named = (Expedition2027.addStop(packed, packed.days[0].id, StopKind.WATER, "Fontaine du village", "", 5) as ExpeditionResult.Ok).expedition
        val water = named.days[0].stops.single()
        assertNull(water.lat)
        assertEquals("Potabilité inconnue.", water.waterFr)
        assertTrue(Expedition2027.addStop(named, named.days[0].id, StopKind.PAUSE, "Point", "", 6, lat = 45.0, lon = null) is ExpeditionResult.Rejected)
        val placed = (Expedition2027.addStop(named, named.days[0].id, StopKind.LODGING, "Refuge choisi", "", 7, 45.1, 6.2) as ExpeditionResult.Ok).expedition
        val refuge = placed.days[0].stops.last()
        assertEquals(45.1, refuge.lat!!, 0.0001)
        assertTrue(refuge.positionSourceFr.contains("choisie"))
        assertFalse(ImageBounds2027.readable(20_000, 20_000))
        assertFalse(ImageBounds2027.readable(0, 10))
        assertTrue(ImageBounds2027.readable(1600, 1200))
        val memory = MemoryPersistence()
        val store = OutdoorUniverseStore(memory)
        store.saveExpedition(placed)
        val id = "xu-e-${placed.id}"
        val lines = memory.lines(id)
        assertTrue(memory.delete(id))
        memory.importAbsent(AtomicOutdoorDocuments.stageId(id), lines)
        val recovered = OutdoorUniverseStore(memory).index().expeditions.single()
        assertEquals(placed.name, recovered.name)
        assertEquals(45.1, recovered.days[0].stops.last().lat!!, 0.0001)
        assertTrue(memory.ids().none { it.startsWith("xu-s-") })
        val heavy = MemoryPersistence()
        heavy.importAbsent("xu-p-abcdefghijklmnop", listOf("1|photo|1", "A".repeat(51 * 1024 * 1024)))
        val refused = runCatching { OutdoorUniverseStore(heavy).exportEncrypted("phrase-secrete-9".toCharArray()) }
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("50 Mio"))
        assertTrue(refused.exceptionOrNull()!!.message!!.contains("Rien n'a été écrit"))
    }

    @Test fun aSourcedPlaceKeepsItsUncertaintyAndTheDateLineStaysShort() {
        val spring = UsefulPlace2027.from(feature("src", OfflineMapLayer.HYDRO_POI, "Fontaine", listOf(GeoPoint(-45.2, 170.1))))
        assertNotNull(spring)
        assertEquals(StopKind.WATER, spring!!.kind)
        assertEquals("Potabilité inconnue.", spring.waterFr)
        assertEquals(-45.2, spring.lat, 0.0001)
        val stream = UsefulPlace2027.from(feature("ruisseau", OfflineMapLayer.STREAMS, "Torrent", listOf(GeoPoint(42.0, 1.0))))
        assertEquals(StopKind.PRACTICAL, stream!!.kind)
        assertEquals("", stream.waterFr)
        assertTrue(stream.detailFr.contains("n'est pas une eau potable"))
        assertNull(UsefulPlace2027.from(feature("vide", OfflineMapLayer.PLACES, "Refuge", emptyList())))
        val refuge = UsefulPlace2027.from(feature("ref", OfflineMapLayer.PLACES, "Refuge de la frontière", listOf(GeoPoint(44.9, 6.9)), access = "sentier"))
        assertEquals(StopKind.LODGING, refuge!!.kind)
        assertTrue(refuge.detailFr.contains("Accès indiqué : sentier"))
        assertTrue(refuge.detailFr.contains("non fournis"))
        val attached = Expedition2027.create("Frontière", ExpeditionKind.TREK, 1, 1) as ExpeditionResult.Ok
        val saved = Expedition2027.addStop(attached.expedition, attached.expedition.days[0].id, refuge.kind, refuge.name, refuge.detailFr, 2, refuge.lat, refuge.lon, refuge.sourceFr, refuge.waterFr)
        assertTrue(saved is ExpeditionResult.Ok)
        val lons = GeoSpan2027.unwrapped(listOf(GeoPoint(-41.0, 179.0), GeoPoint(-41.2, -179.0)))
        assertEquals(179.0, lons[0], 0.0001)
        assertEquals(181.0, lons[1], 0.0001)
        assertTrue(GeoSpan2027.crossesAntimeridian(GeoPoint(-41.0, 179.0), GeoPoint(-41.2, -179.0)))
    }

    private fun feature(id: String, layer: OfflineMapLayer, name: String, path: List<GeoPoint>, access: String? = null) =
        OfflineMapFeature(id, layer, "point", if (path.isEmpty()) emptyList() else listOf(path), MapBounds(-180.0, -85.0, 180.0, 85.0), name, null, null, access)

    private fun outdoorActivity(id: String, title: String) = Activity(
        id, "hike", 1_700_000_000_000, "Europe/Paris", duration = 1000, distanceM = 2000.0,
        sources = listOf(Source(Origin.MEASURED, OutdoorJournal.SOURCE, "outdoor:${id.removePrefix("outdoor-")}", 1_700_000_000_000)),
        notes = title, rawObservationIds = setOf("outdoor:${id.removePrefix("outdoor-")}"), reviewState = ReviewState.VERIFIED,
        effortContinuity = EffortContinuity.CONTINUOUS,
    )

    private fun elevations(values: List<Int>) = routeOf("profil", values.mapIndexed { index, z ->
        GeoPoint(45.0 + index * 0.001, 6.0, z.toDouble())
    }, emptyList())

    private fun points(lat: Double, lon: Double, count: Int, elevation: Int?): List<GeoPoint> =
        (0 until count).map { index -> GeoPoint(lat + index * 0.00008, lon, elevation?.let { it + index * 0.01 }) }

    private fun routeOf(name: String, points: List<GeoPoint>, elevationSegments: List<List<GeoPoint>>): RunningRoute {
        val distance = points.zipWithNext { a, b -> RouteMath.distance(a, b) }.sum()
        return RunningRoute(
            name, name, points.first(), points, distance, null, null,
            ascentM = null, mode = RunMode.TRAIL, computedAt = 1, travel = TravelMode.WALK,
            segments = emptyList(), elevationSegments = elevationSegments, imported = elevationSegments.isEmpty(),
        )
    }
}

private class MemoryPersistence : OutingPersistence {
    private val data = linkedMapOf<String, List<String>>()
    override fun append(id: String, line: String) { data[id] = (data[id] ?: emptyList()) + line }
    override fun lines(id: String) = data[id] ?: emptyList()
    override fun importAbsent(id: String, lines: List<String>) {
        require(id !in data)
        data[id] = lines
    }
    override fun ids() = data.keys.toList()
    override fun delete(id: String) = data.remove(id) != null
}
